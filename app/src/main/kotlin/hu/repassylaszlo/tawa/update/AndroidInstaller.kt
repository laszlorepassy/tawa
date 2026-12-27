package hu.repassylaszlo.tawa.update

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.SessionParams
import android.net.ConnectivityManager
import android.provider.Settings
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.repassylaszlo.tawa.core.ui.platform.installedBuild
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

private const val ACTION_INSTALL_STATUS = "hu.repassylaszlo.tawa.INSTALL_STATUS"

/** Installs the APK of a new version over the app. Android only takes one with the same signature. */
class AndroidInstaller @Inject constructor(@ApplicationContext private val context: Context) : UpdateInstaller {
    private val installer get() = context.packageManager.packageInstaller

    /** Only a published build has a time; one from the source has another signature. */
    override val isAvailable: Boolean by lazy { context.installedBuild()?.time != null }

    override val isAllowed: Boolean get() = context.packageManager.canRequestPackageInstalls()

    override val isNetworkFree: Boolean
        get() = !context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered

    override val reopens = false

    override fun fileName(version: String) = "tawa-$version.apk"

    override fun askToAllow() {
        val page = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
        try {
            context.startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            // A phone without that page: the APK can still be installed by hand.
            return
        }
    }

    @Suppress("InjectDispatcher")
    override suspend fun install(file: String, byUser: Boolean): InstallResult {
        val id = withContext(Dispatchers.IO) { write(File(file)) } ?: return InstallResult.FAILED
        return commit(id, byUser)
    }

    /** Hands [file] over to the system; `null` if it does not take it. */
    private fun write(file: File): Int? {
        val params = SessionParams(SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
            // Android may ask all the same, for example at the first time.
            setRequireUserAction(SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        var id: Int? = null
        return try {
            id = installer.createSession(params)
            installer.openSession(id).use { copy(file, it) }
            id
        } catch (_: IOException) {
            id?.let(::abandon)
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun copy(file: File, session: PackageInstaller.Session) =
        session.openWrite("tawa", 0, file.length()).use { target ->
            file.inputStream().use { it.copyTo(target) }
            session.fsync(target)
        }

    private suspend fun commit(id: Int, byUser: Boolean): InstallResult = suspendCancellableCoroutine { waiting ->
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(received: Context, intent: Intent) {
                if (intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != id) return
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION && byUser) {
                    // The answer comes in another broadcast.
                    val question = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) ?: return
                    context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return
                }
                context.unregisterReceiver(this)
                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) abandon(id)
                if (waiting.isActive) waiting.resume(resultOf(status))
            }
        }
        context.registerReceiver(receiver, IntentFilter(ACTION_INSTALL_STATUS), Context.RECEIVER_NOT_EXPORTED)
        // Mutable: the system puts the status in it.
        val answer = PendingIntent.getBroadcast(
            context,
            id,
            Intent(ACTION_INSTALL_STATUS).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        installer.openSession(id).use { it.commit(answer.intentSender) }
    }

    private fun abandon(id: Int) {
        try {
            installer.abandonSession(id)
        } catch (_: SecurityException) {
            // It is over already.
            return
        }
    }

    /** Refused by the owner, or put off until Android may ask them. */
    private fun resultOf(status: Int): InstallResult = when (status) {
        PackageInstaller.STATUS_PENDING_USER_ACTION,
        PackageInstaller.STATUS_FAILURE_ABORTED,
        PackageInstaller.STATUS_SUCCESS,
        -> InstallResult.NOT_NOW
        else -> InstallResult.FAILED
    }
}
