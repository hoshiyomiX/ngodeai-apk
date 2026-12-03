package id.ngodeai.engine

import android.content.Context

/**
 * CrashGuard v0.3.3: ter-install dari NgodeApp.attachBaseContext (fase PALING
 * awal, sebelum Activity). Tulis crash report via AppLog.writeReport
 * (app-specific dir — PASTI writable), lalu delegasi ke handler default.
 * Tidak pernah melempar.
 */
object CrashGuard {

    fun install(context: Context) {
        val appContext = context.applicationContext
        AppLog.init(appContext)
        val previous = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val detail = runCatching {
                buildString {
                    appendLine("stacktrace:")
                    appendLine(throwable.stackTraceToString())
                    appendLine("thread: ${thread.name}")
                    appendLine("app version: 0.3.3")
                    appendLine()
                    appendLine("--- breadcrumbs (AppLog buffer) ---")
                    AppLog.snapshot().forEach { appendLine(it) }
                }.toString()
            }.getOrDefault("gagal kumpulkan detail: ${throwable.message}")

            runCatching { AppLog.writeReport("CRASH", detail) }
            runCatching { previous?.uncaughtException(thread, throwable) }
        }
    }
}
