package id.ngodeai.engine

import android.content.Context

/**
 * CrashGuard (L2): pasang UncaughtExceptionHandler → tulis section crash
 * (stacktrace + snapshot logcat) ke /sdcard/ngoding-logcat.txt, lalu
 * delegasikan ke handler default (agar sistem tetap menampilkan dialog crash).
 */
object CrashGuard {

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val recorder = LogcatRecorder.get()
                val detail = buildString {
                    appendLine("stacktrace:")
                    appendLine(throwable.stackTraceToString())
                    appendLine("thread: ${thread.name}")
                    appendLine()
                    appendLine("--- logcat buffer ---")
                    recorder?.snapshot()?.forEach { appendLine(it) }
                }.toString()

                val file = java.io.File("/sdcard", LogcatRecorder.LOG_FILE)
                file.parentFile?.mkdirs()
                file.appendText(
                    "\n===== CRASH @ " +
                        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
                            .format(java.util.Date()) +
                        " =====\n" + detail + "\n"
                )
                android.util.Log.e("CrashGuard", "crash tersimpan: ${file.absolutePath}")
            }
            // tetap jalankan handler default (dialog crash / restart oleh sistem)
            previous?.uncaughtException(thread, throwable)
        }
    }
}
