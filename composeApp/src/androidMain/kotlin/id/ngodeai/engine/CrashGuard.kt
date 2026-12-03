package id.ngodeai.engine

/**
 * CrashGuard v0.3.2: handler crash yang TIDAK PERNAH melempar.
 * Tulis crash report ke /sdcard/ngoding-logcat.txt (append) lalu delegasi
 * ke handler default sistem.
 */
object CrashGuard {

    fun install(context: android.content.Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            // Semua langkah di-guard: menulis crash report tidak boleh crash lagi
            val detail = runCatching {
                buildString {
                    appendLine("stacktrace:")
                    appendLine(throwable.stackTraceToString())
                    appendLine("thread: ${thread.name}")
                    appendLine()
                    appendLine("--- logcat buffer ---")
                    id.ngodeai.engine.LogcatRecorder.get()?.snapshot()?.forEach { appendLine(it) }
                }.toString()
            }.getOrDefault("gagal kumpulkan detail: ${throwable.message}")

            runCatching {
                val file = java.io.File("/sdcard", LogcatRecorder.LOG_FILE)
                file.parentFile?.mkdirs()
                file.appendText(
                    "\n===== CRASH @ " +
                        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
                            .format(java.util.Date()) +
                        " =====\n" + detail + "\n"
                )
            }
            runCatching { previous?.uncaughtException(thread, throwable) }
        }
    }
}
