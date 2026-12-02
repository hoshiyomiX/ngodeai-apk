package id.ngodeai.apk

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File

/**
 * Menyusun dan menjalankan perintah:
 *   proot -0 -r <rootfs> <binds> /usr/bin/env -u LD_PRELOAD … \
 *     ngodeai -c <projectDir> -p <prompt>
 * di dalam rootfs Ubuntu (tanpa root).
 *
 * Config provider CLI ditulis ke $HOME/.ngodeai/.ngode.json di dalam rootfs
 * (urutan prioritas CLI: custom > anthropic > openai > gemini).
 */
class ProotSession(private val ctx: Context) {

    @Volatile private var currentProcess: Process? = null

    /** Jalankan satu prompt ke CLI (mode non-interaktif). Blokir; panggil dari worker thread. */
    fun runPrompt(prompt: String, projectDir: String, cfg: JSONObject, onChunk: ((String) -> Unit)? = null): String {
        val rt = BootstrapManager.runtimeDir(ctx)
        val rootfs = File(rt, "rootfs")
        BootstrapManager.ensureRootfsDirs(rootfs)

        val proot = File(rt, "proot")
        val ngodeai = File(rt, "ngodeai")
        require(proot.exists() && ngodeai.exists()) { "runtime belum lengkap (proot/ngodeai hilang)" }

        writeNgodeConfig(rootfs, cfg)

        val cmd = mutableListOf(
            proot.absolutePath,
            "-0",                       // anggap root di dalam rootfs
            "-r", rootfs.absolutePath,
            // bind penting agar CLI bisa akses project, DNS, dan device
            "-b", "/sdcard:/sdcard",
            "-b", "${rootfs.absolutePath}/dev:/dev",
            "-b", "${rootfs.absolutePath}/proc:/proc",
            "-b", "${rootfs.absolutePath}/sys:/sys",
            "-b", "${ctx.cacheDir.absolutePath}:/tmp",
            "-w", projectDir,           // working dir di dalam rootfs
            "/usr/bin/env", "-u", "LD_PRELOAD",
            "HOME=/root", "TMPDIR=/tmp", "PATH=/usr/local/bin:/usr/bin:/bin",
        )

        // Env API key juga (ketahanan bila config file gagal dibaca)
        for (key in ENV_KEYS) {
            val v = cfg.optString(key, "")
            if (v.isNotBlank()) cmd.add("$key=$v")
        }

        cmd.add(ngodeai.absolutePath)
        cmd.add("-c")
        cmd.add(projectDir)
        cmd.add("-p")
        cmd.add(prompt)

        Log.i(TAG, "menjalankan proot (prompt ${prompt.length} char)")
        val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
        currentProcess = proc

        val out = StringBuilder()
        val reader = Thread {
            proc.inputStream.bufferedReader().forEachLine { line ->
                out.appendLine(line)
                onChunk?.invoke(line)
            }
        }.apply { isDaemon = true; start() }

        return try {
            val code = proc.waitFor()
            reader.join(5_000)
            val text = out.toString().ifBlank { "(tanpa keluaran)" }
            if (code == 0) text
            else throw IllegalStateException("CLI exit $code:\n${text.takeLast(2000)}")
        } finally {
            currentProcess = null
        }
    }

    /**
     * Tulis config global CLI ($HOME/.ngodeai/.ngode.json) ke dalam rootfs
     * sebelum proses proot dijalankan, berdasar pengaturan user.
     */
    private fun writeNgodeConfig(rootfs: File, cfg: JSONObject) {
        val provider = cfg.optString("provider", "anthropic").ifBlank { "anthropic" }
        val keyField = when (provider) {
            "openai" -> "OPENAI_API_KEY"
            "gemini" -> "GEMINI_API_KEY"
            "custom" -> "CUSTOM_API_KEY"
            else -> "ANTHROPIC_API_KEY"
        }
        val apiKey = cfg.optString(keyField, "")
        if (apiKey.isBlank()) return // biarkan CLI pakai config yang sudah ada

        val providerJson = JSONObject().put("apiKey", apiKey)
        cfg.optString("model", "").takeIf { it.isNotBlank() }?.let { providerJson.put("model", it) }
        cfg.optString("baseUrl", "").takeIf { it.isNotBlank() }?.let { providerJson.put("baseUrl", it) }

        val config = JSONObject()
            .put("providers", JSONObject().put(provider, providerJson))
            .put("autoCompact", true)

        val dir = File(rootfs, "root/.ngodeai")
        dir.mkdirs()
        File(dir, ".ngode.json").writeText(config.toString())
    }

    /** Hentikan proses CLI yang berjalan. */
    fun cancel() {
        currentProcess?.destroy()
    }

    companion object {
        private const val TAG = "ProotSession"
        val ENV_KEYS = listOf(
            "ANTHROPIC_API_KEY", "OPENAI_API_KEY", "GEMINI_API_KEY", "CUSTOM_API_KEY",
        )
    }
}
