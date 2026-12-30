package hu.repassylaszlo.tawa.reminding

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.COME_BACK_DEFAULT_MINUTE
import hu.repassylaszlo.tawa.domain.ComeBack
import hu.repassylaszlo.tawa.domain.at
import hu.repassylaszlo.tawa.domain.isDue
import hu.repassylaszlo.tawa.portability.SettingKeys
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/** How long an app just started waits, so that the sync can bring what was done elsewhere. */
private val SETTLE_TIME = 1.minutes

/** The choice of the come-back reminder and when it last sounded, both of this device only. */
class ComeBackStore(private val dataStore: DataStore<Preferences>) {
    /** After how many missed days it sounds; `null` while it is off, as it is at first. */
    val afterDays: Flow<Int?> = dataStore.data.map { it[AFTER_DAYS_KEY]?.toIntOrNull() }

    // Suppressed because `detektMain` cannot see that `DataStore<Preferences>.edit` suspends.
    @Suppress("RedundantSuspendModifier")
    suspend fun setAfterDays(days: Int?) {
        dataStore.edit { if (days == null) it.remove(AFTER_DAYS_KEY) else it[AFTER_DAYS_KEY] = days.toString() }
    }

    @Suppress("RedundantSuspendModifier")
    suspend fun lastSounded(): LocalDate? =
        dataStore.data.map { stored -> stored[SOUNDED_KEY]?.let(LocalDate::parse) }.first()

    @Suppress("RedundantSuspendModifier")
    suspend fun recordSounded(date: LocalDate) {
        dataStore.edit { it[SOUNDED_KEY] = date.toString() }
    }

    companion object {
        private val AFTER_DAYS_KEY = stringPreferencesKey("come_back_after_days")
        private val SOUNDED_KEY = stringPreferencesKey("come_back_sounded")

        /** For the backups. */
        val KEYS = SettingKeys(texts = listOf(AFTER_DAYS_KEY))
    }
}

/** The gentle reminder after some missed days. Each platform asks it now and then, and shows it its own way. */
class ComeBackReminder(
    private val daos: Daos,
    private val store: ComeBackStore,
    private val timeProvider: TimeProvider,
    private val sittingStore: SittingStore,
    /** Brings in what was done on other devices; only asked when the reminder is about to sound. */
    private val catchUp: suspend () -> Unit,
) {
    /** [post] shows it, and returns `false` if it could not. */
    suspend fun soundIfDue(post: () -> Boolean) {
        if (sittingStore.running.value != null || !isDue()) return
        catchUp()
        if (isDue() && post()) store.recordSounded(timeProvider.today())
    }

    private suspend fun isDue(): Boolean {
        val afterDays = store.afterDays.first() ?: return false
        val practices = daos.practiceDao.findAllSnapshot().filterNot { it.archived }.map { it.id }.toSet()
        // At the earliest of the reminder times.
        val minute = daos.reminderSlotDao.observeAll().first()
            .filter { it.enabled && it.practiceId in practices }
            .minOfOrNull { it.minuteOfDay }
        val state = ComeBack(
            afterDays = afterDays,
            lastDone = daos.entryDao.findLastDoneDate()?.let(LocalDate::parse),
            lastSounded = store.lastSounded(),
            hasPractice = practices.isNotEmpty(),
            minute = minute ?: COME_BACK_DEFAULT_MINUTE,
        )
        return state.isDue(timeProvider.now().at(timeProvider.zone()))
    }
}

/** The come-back reminder of an app that shows it on its own screen, on the desktop and on the web. */
class ComeBackWatch(
    private val reminder: ComeBackReminder,
    private val timeProvider: TimeProvider,
    private val onSound: () -> Unit,
) {
    private val startedAt = timeProvider.now()
    private val mutableShown = MutableStateFlow(false)
    val shown: StateFlow<Boolean> = mutableShown.asStateFlow()

    /** Called every few seconds, but not while the reminders are paused or held back. */
    suspend fun tick() {
        if (timeProvider.now() - startedAt < SETTLE_TIME) return
        reminder.soundIfDue {
            mutableShown.value = true
            onSound()
            true
        }
    }

    fun dismiss() {
        mutableShown.value = false
    }
}
