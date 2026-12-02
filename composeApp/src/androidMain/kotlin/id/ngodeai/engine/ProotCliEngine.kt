package id.ngodeai.engine

import android.content.Context
import android.util.Log
import id.ngodeai.data.model.NgodeSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Menjalankan ngodeai-cli di dalam proot (dipindah dari ProotSession, v0.3):
 * - API key lewat FILE config (permission 600), bukan env — tertutup dari
 *   /proc/<pid>/environ (temuan audit).
 * - argv standard upstream: -c <dir> -p <prompt> (+ --debug untuk feed K4).
 * - TANPA modifikasi upstream (audit 2026-12-02).
 */
class ProotCliEngine(private val ctx: Context) {

    @Volatile private var currentProcess: Process? = null

    /**
     * Jalankan satu prompt (non-interaktif). Streaming stdout via onLine.
     * stderr diserap utk feed (K4); keluaran final = stdout.
     */
    suspend fun runPrompt(
        prompt: String,
        projectDir: String,
        settings: NgodeSettings,
        onLine: ((String) -> Unit)? = null,
        onStderrLine: ((String) -> Unit)? = null,
    ): String = withContext(Dispatchers.IO) {
        val rt = BootstrapManager.runtimeDir(ctx)
        val rootfs = File(rt, "rootfs")
        BootstrapManager.ensureRootfsDirs(rootfs)
        BootstrapManager.writeCliConfig(ctx, settings)

        val proot = File(rt, "proot")
        val ngodeai = File(rt, "ngodeai")
        require(proot.exists() && ngodeai.exists()) { "runtime belum lengkap (proot/ngodeai hilang)" }

        val cmd = mutableListOf(
            proot.absolutePath,
            "-0",
            "-r", rootfs.absolutePath,
            "-b", "/sdcard:/sdcard",
            "-b", "${rootfs.absolutePath}/dev:/dev",
            "-b", "${rootfs.absolutePath}/proc:/proc",
            "-b", "${rootfs.absolutePath}/sys:/sys",
            "-b", "${ctx.cacheDir.absolutePath}:/tmp",
            "-w", projectDir,
            "/usr/bin/env", "-u", "LD_PRELOAD",
            "HOME=/root",
            "NGODEAI_DATA_DIR=/root/.ngodeai", // config di sini (file 600)
            "TMPDIR=/tmp",
            "PATH=/usr/local/bin:/usr/bin:/bin",
        )
        cmd.add(ngodeai.absolutePath)
        cmd.add("-c"); cmd.add(projectDir)
        cmd.add("-p"); cmd.add(prompt)
        // cmd.add("--debug") // K4: feed tool-call via stderr

        Log.i(TAG, "proot run (prompt ${prompt.length} char)")
        val proc = ProcessBuilder(cmd).redirectErrorStream(false).start()
        currentProcess = proc

        val out = StringBuilder()
        val outReader = Thread {
            proc.inputStream.bufferedReader().forEachLine { line ->
                out.appendLine(line)
                onLine?.invoke(line)
            }
        }.apply { isDaemon = true; start() }
        val errReader = Thread {
            proc.errorStream.bufferedReader().forEachLine { line -> onStderrLine?.invoke(line) }
        }.apply { isDaemon = true; start() }

        try {
            val code = proc.waitFor()
            outReader.join(5_000)
            errReader.join(2_000)
            val text = out.toString().ifBlank { "(tanpa keluaran)" }
            if (code == 0) text
            else throw IllegalStateException("CLI exit $code:\n${text.takeLast(2000)}")
        } finally {
            currentProcess = null
        }
    }

    fun cancel() {
        currentProcess?.destroy()
    }

    companion object { private const val TAG = "ProotCliEngine" }
}
