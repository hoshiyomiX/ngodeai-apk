package id.ngodeai.engine

import android.content.Context
import android.util.Log
import id.ngodeai.data.model.NgodeSettings
import id.ngodeai.data.model.ToolFeedItem
import id.ngodeai.viewmodel.ToolFeedParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Engine CLI via proot (v0.4): argv standard upstream tanpa fork.
 * - API key via FILE config (600) — tertutup dari /proc environ.
 * - stderr `--debug` → ToolFeedParser (sumber A feed).
 * - TerminalWatcher (sumber B) opsional via collectFeed=true.
 */
class ProotCliEngine(private val ctx: Context) {

    @Volatile private var currentProcess: Process? = null
    private val feedParser = ToolFeedParser()

    suspend fun runPrompt(
        prompt: String,
        projectDir: String,
        settings: NgodeSettings,
        collectFeed: Boolean = true,
        onFeed: ((ToolFeedItem) -> Unit)? = null,
    ): Pair<String, List<ToolFeedItem>> = withContext(Dispatchers.IO) {
        val rt = BootstrapManager.runtimeDir(ctx)
        val rootfs = File(rt, "rootfs")
        BootstrapManager.ensureRootfsDirs(rootfs)
        BootstrapManager.writeCliConfig(ctx, settings)

        val proot = File(rt, "proot")
        val ngodeai = File(rt, "ngodeai")
        require(proot.exists() && ngodeai.exists()) { "runtime belum terpasang" }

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
            "NGODEAI_DATA_DIR=/root/.ngodeai",
            "TMPDIR=/tmp",
            "PATH=/usr/local/bin:/usr/bin:/bin",
        )
        cmd.add(ngodeai.absolutePath)
        cmd.add("-c"); cmd.add(projectDir)
        cmd.add("-p"); cmd.add(prompt)
        if (collectFeed && onFeed != null) cmd.add("--debug")

        Log.i(TAG, "proot run (prompt ${prompt.length} char, feed=$collectFeed)")
        val proc = ProcessBuilder(cmd).redirectErrorStream(false).start()
        currentProcess = proc

        val out = StringBuilder()
        val feed = mutableListOf<ToolFeedItem>()

        val outReader = Thread {
            proc.inputStream.bufferedReader().forEachLine { out.appendLine(it) }
        }.apply { isDaemon = true; start() }

        val errReader = if (collectFeed && onFeed != null) Thread {
            proc.errorStream.bufferedReader().forEachLine { line ->
                feedParser.parseLine(line)?.let { item ->
                    feed.add(item)
                    onFeed.invoke(item)
                }
            }
        }.apply { isDaemon = true; start() } else null

        try {
            val code = proc.waitFor()
            outReader.join(5_000)
            errReader?.join(2_000)
            val text = out.toString().ifBlank { "(tanpa keluaran)" }
            if (code == 0) text to feed
            else throw IllegalStateException("CLI exit $code:\n${text.takeLast(2000)}")
        } finally {
            currentProcess = null
        }
    }

    fun cancel() { currentProcess?.destroy() }

    companion object { private const val TAG = "ProotCliEngine" }
}
