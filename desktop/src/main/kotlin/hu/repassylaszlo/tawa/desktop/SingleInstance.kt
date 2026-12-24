package hu.repassylaszlo.tawa.desktop

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileLock
import kotlin.concurrent.thread

private const val TIMEOUT_MILLIS = 3000
private const val LAST_PORT = 65535
private const val QUIT_ATTEMPTS = 50
private const val QUIT_PAUSE_MILLIS = 200L

/** What a second start asks of the app that is already running. */
enum class Request { SHOW, STAY, QUIT }

/**
 * Keeps the app to one copy for each data folder: the first one holds a lock there and listens on a port of this PC
 * only, whose number it leaves next to the lock.
 */
class SingleInstance private constructor(
    // Held for as long as the app runs.
    @Suppress("unused") private val lock: FileLock,
    private val server: ServerSocket,
) {
    fun listen(onRequest: (Request) -> Unit) {
        thread(isDaemon = true, name = "single-instance") {
            while (true) {
                try {
                    val name = server.accept().use { socket ->
                        socket.soTimeout = TIMEOUT_MILLIS
                        socket.getInputStream().bufferedReader().readLine()
                    }
                    Request.entries.firstOrNull { it.name == name }?.let(onRequest)
                } catch (_: IOException) {
                    // That caller is gone; the next one may be fine.
                    continue
                }
            }
        }
    }

    companion object {
        /** `null` when the app is already running. */
        fun claim(folder: DataFolder): SingleInstance? {
            val lock = tryLock(folder.resolve("tawa.lock")) ?: return null
            val server = ServerSocket(0, 0, InetAddress.getLoopbackAddress())
            folder.resolve("tawa.port").writeText(server.localPort.toString())
            return SingleInstance(lock, server)
        }

        /** `null` if the file is missing or damaged, for example because it is just being written. */
        private fun portIn(folder: DataFolder): Int? = try {
            folder.resolve("tawa.port").readText().trim().toIntOrNull()?.takeIf { it in 1..LAST_PORT }
        } catch (_: IOException) {
            null
        }

        fun send(folder: DataFolder, request: Request) {
            val port = portIn(folder) ?: return
            try {
                Socket(InetAddress.getLoopbackAddress(), port).use {
                    it.getOutputStream().write("${request.name}\n".toByteArray())
                }
            } catch (_: IOException) {
                return
            }
        }

        /** Asks a running app to close and waits until it has; for the installer. */
        fun quitRunning(folder: DataFolder) {
            repeat(QUIT_ATTEMPTS) { attempt ->
                tryLock(folder.resolve("tawa.lock"))?.let {
                    it.channel().close()
                    return
                }
                if (attempt == 0) send(folder, Request.QUIT)
                Thread.sleep(QUIT_PAUSE_MILLIS)
            }
        }

        private fun tryLock(file: File): FileLock? {
            val channel = RandomAccessFile(file, "rw").channel
            return channel.tryLock() ?: null.also { channel.close() }
        }
    }
}
