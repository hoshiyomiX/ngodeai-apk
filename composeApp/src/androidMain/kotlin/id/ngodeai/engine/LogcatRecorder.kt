package id.ngodeai.engine

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * LogcatRecorder (L1): SATU proses `logcat --pid=<self>` berjalan sejak app
 * start; output di-stream ke ring buffer in-memory (mem-limit, tanpa I/O
 * berulang — sesuai kebutuhan "tidak overhead read logs").
 *
 * Dump manual/crash: flush ring buffer + marker ke /sdcard/ngoding-logcat.txt
 * (append, satu file tetap sesuai spesifikasi user).
 */
class LogcatRecorder private constructor(private val appContext: Context) {

    companion object {
        const val LOG_FILE = "ngoding-logcat.txt"
        private const val RING_MAX_LINES = 4000          // ±1–2 MB worst case
        private const val TAG = "LogcatRecorder"

        @Volatile private var instance: LogcatRecorder? = null

        /** Panggil sekali di Application/Activity onCreate. */
        fun start(context: Context): LogcatRecorder {
            return instance ?: synchronized(this) {
                instance ?: LogcatRecorder(context.applicationContext).also {
                    it.begin()
                    instance = it
                }
            }
        }

        fun get(): LogcatRecorder? = instance
    }

    private val ring = ArrayDeque<String>(RING_MAX_LINES)
    private val lock = Any()
    private val startedAt = System.currentTimeMillis()
    private var process: Process? = null
    private var readerThread: Thread? = null

    val logFile: File get() = File("/sdcard", LOG_FILE)

    private fun begin() {
        runCatching {
            // --pid=<self>: hanya log app ini (kecil & relevan); -v time utk timestamp
            val pid = android.os.Process.myPid()
            val p = ProcessBuilder("logcat", "-v", "time", "--pid=$pid")
                .redirectErrorStream(true)
                .start()
            process = p
            readerThread = Thread {
                try {
                    p.inputStream.bufferedReader().forEachLine { line -> append(line) }
                } catch (e: Exception) {
                    Log.w(TAG, "logcat reader stop: ${e.message}")
                }
            }.apply { isDaemon = true; name = "logcat-recorder"; start() }
            Log.i(TAG, "logcat recording mulai (pid=$pid)")
        }.onFailure { Log.e(TAG, "gagal mulai logcat: ${it.message}") }
    }

    private fun append(line: String) {
        synchronized(lock) {
            if (ring.size >= RING_MAX_LINES) ring.removeFirst()
            ring.addLast(line)
        }
    }

    /** Snapshot buffer (dipakai dump & crash). */
    fun snapshot(): List<String> = synchronized(lock) { ring.toList() }

    /**
     * Tulis section log ke /sdcard/ngoding-logcat.txt (append).
     * @return deskripsi hasil utk UI (path + bytes)
     */
    fun dump(reason: String): String {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val header = buildString {
            appendLine()
            appendLine("===== dump $reason @ $ts (uptime ${((System.currentTimeMillis() - startedAt) / 1000)}s) =====")
        }
        val body = snapshot().joinToString("\n")
        return try {
            logFile.parentFile?.mkdirs()
            logFile.appendText(header + body + "\n")
            Log.i(TAG, "dump '$reason' → ${logFile.absolutePath} (${logFile.length()} bytes)")
            "tersimpan: ${logFile.absolutePath} (${logFile.length() / 1024} KB)"
        } catch (e: Exception) {
            Log.e(TAG, "dump gagal: ${e.message}")
            "gagal menulis: ${e.message}"
        }
    }

    /** Hentikan proses logcat (dipanggil saat app benar-benar mati). */
    fun stop() {
        runCatching { process?.destroy() }
    }
}
