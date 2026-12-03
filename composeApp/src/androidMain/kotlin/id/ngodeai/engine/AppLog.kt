package id.ngodeai.engine

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * AppLog v0.3.3 — logger sendiri yang PASTI bisa ditulis:
 *
 * Masalah yang diperbaiki:
 *  1. Binary `logcat` oleh app normal TIDAK punya akses (group log privilege)
 *     → buffer selalu kosong. Kini: breadcrumb logger internal + tetap coba
 *     logcat (jika ROM mengizinkan READ_LOGS ter-grant).
 *  2. Scoped storage Android 10+: /sdcard root TIDAK bisa ditulis walau
 *     permission deklarasi ada → kini PRIMARY ke app-specific dir
 *     /sdcard/Android/data/id.ngodeai.apk/files/ (selalu writable, tetap
 *     terlihat di file manager), dengan /sdcard/ngoding-logcat.txt sebagai
 *     best-effort sekunder.
 *
 * Ring buffer in-memory + breadcrumb (dipanggil dari kode app).
 */
object AppLog {

    private const val RING_MAX = 4000
    private val ring = ArrayDeque<String>(RING_MAX)
    private val lock = Any()
    private var appDir: File? = null
    private var startedAt = 0L

    fun init(context: Context) {
        startedAt = System.currentTimeMillis()
        appDir = context.getExternalFilesDir(null) // /sdcard/Android/data/<pkg>/files
        i("AppLog", "init ok; dir=${appDir?.absolutePath}")
        // tetap coba logcat binary (READ_LOGS ter-grant pada beberapa ROM/adb)
        runCatching { startLogcatProcess() }
    }

    fun i(tag: String, msg: String) = log("I", tag, msg)
    fun w(tag: String, msg: String) = log("W", tag, msg)
    fun e(tag: String, msg: String, err: Throwable? = null) = log("E", tag, msg + (err?.let { " :: ${it.message}" } ?: ""))

    private fun log(level: String, tag: String, msg: String) {
        runCatching { when (level) { "E" -> Log.e(tag, msg); "W" -> Log.w(tag, msg); else -> Log.i(tag, msg) } }
        val ts = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        synchronized(lock) {
            if (ring.size >= RING_MAX) ring.removeFirst()
            ring.addLast("$ts $level/$tag: $msg")
        }
    }

    fun snapshot(): List<String> = synchronized(lock) { ring.toList() }

    private var logcatProc: Process? = null

    /** Best-effort: hanya jalan bila ROM memberi akses (READ_LOGS via adb dsb). */
    private fun startLogcatProcess() {
        val pid = android.os.Process.myPid()
        val p = ProcessBuilder("logcat", "-v", "time", "--pid=$pid").start()
        logcatProc = p
        Thread {
            try {
                p.inputStream.bufferedReader().forEachLine { line ->
                    synchronized(lock) {
                        if (ring.size >= RING_MAX) ring.removeFirst()
                        ring.addLast("[logcat] $line")
                    }
                }
            } catch (_: Exception) { /* akses ditolak — breadcrumb cukup */ }
        }.apply { isDaemon = true; start() }
    }

    /**
     * Tulis report ke file. PRIMARY: app-specific dir (pasti writable).
     * SEKUNDER: /sdcard/ngoding-logcat.txt (bila scoped storage mengizinkan).
     * @return pesan hasil utk UI/log
     */
    fun writeReport(title: String, body: String): String {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val content = "\n===== $title @ $ts (uptime ${((System.currentTimeMillis() - startedAt) / 1000)}s) =====\n" + body + "\n"
        val results = mutableListOf<String>()

        // PRIMARY: app-specific external (selalu writable API 19+, tanpa permission)
        runCatching {
            val f = File(appDir ?: throw IllegalStateException("appDir null"), "ngoding-logcat.txt")
            f.appendText(content)
            results.add("tersimpan: ${f.absolutePath} (${f.length() / 1024} KB)")
        }.onFailure { results.add("gagal(app-dir): ${it.message}") }

        // SEKUNDER: /sdcard/ngoding-logcat.txt (best-effort, sesuai kebiasaan user)
        runCatching {
            val f2 = File("/sdcard", "ngoding-logcat.txt")
            f2.appendText(content)
            results.add("tersimpan: ${f2.absolutePath}")
        }.onFailure { results.add("( /sdcard langsung ditolak: ${it.message?.take(60)} )") }

        val joined = results.joinToString(" | ")
        Log.i("AppLog", "writeReport: $joined")
        return joined
    }

    fun dumpText(reason: String): String =
        writeReport("dump $reason", snapshot().joinToString("\n"))
}
