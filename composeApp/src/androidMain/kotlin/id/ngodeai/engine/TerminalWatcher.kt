package id.ngodeai.engine

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Sumber B — TerminalWatcher: proses watcher kecil (bash + parsing /proc)
 * di dalam proot yang meng-emit ndjson proses turunan CLI ±1 Hz:
 *   {"pid":..,"ppid":..,"exe":"git","args":"status","cwd":"/sdcard/x","state":"R"}
 * Menutup gap visibilitas karena upstream belum mengekspos event tool via stdout.
 */
class TerminalWatcher(private val ctx: Context) {

    /** Skrip watcher (dijalankan di dalam proot, output ndjson ke stdout). */
    private fun watcherScript(): String = """
        #!/bin/bash
        # emit ndjson proses turunan shell agent (skipped 3 level: bash/proot/env)
        while true; do
          for p in /proc/[0-9]*; do
            pid=@P@{p##*/}
            [ -r "@P@p/cmdline" ] || continue
            cmd=$(tr '\0' ' ' < "@P@p/cmdline" 2>/dev/null)
            case "@P@cmd" in
              *proot*|*ngodeai*|*watcher*|*bash\ -c*) continue ;;
              *./*|*/bin/*) ;;
              *) continue ;;
            esac
            ppid=$(awk '/^PPid:/{print $2}' "@P@p/status" 2>/dev/null)
            cwd=$(readlink "@P@p/cwd" 2>/dev/null)
            state=$(awk '/^State:/{print $2}' "@P@p/status" 2>/dev/null)
            printf '{"pid":%s,"ppid":%s,"args":"%s","cwd":"%s","state":"%s"}\n' \
              "@P@pid" "@P@{ppid:-0}" "@P@cmd" "@P@{cwd:-}" "@P@{state:-}"
          done
          sleep 1
        done
    """.trimIndent()

    /**
     * Jalankan watcher sampai proses utama selesai (dipanggil dari ProotCliEngine
     * via withContext; watcher dibunuh bersama proses utama).
     * @return baris ndjson yang terkumpul (untuk feed/replay).
     */
    suspend fun collectWhile(process: Process): List<String> = withContext(Dispatchers.IO) {
        val rt = BootstrapManager.runtimeDir(ctx)
        val script = File(ctx.cacheDir, "ndwatch.sh")
        script.writeText(watcherScript().replace("@P@", "$"))
        script.setExecutable(true)

        val watcher = ProcessBuilder(
            File(rt, "proot").absolutePath,
            "-0", "-r", File(rt, "rootfs").absolutePath,
            "-b", "${ctx.cacheDir.absolutePath}:/tmp",
            "/bin/bash", "/tmp/ndwatch.sh",
        ).start()

        val lines = mutableListOf<String>()
        val reader = Thread {
            watcher.inputStream.bufferedReader().forEachLine { line ->
                if (line.trim().startsWith("{")) lines.add(line)
            }
        }.apply { isDaemon = true; start() }

        try {
            process.waitFor()
        } finally {
            watcher.destroy()
            reader.join(2_000)
        }
        lines
    }

    companion object { private const val TAG = "TerminalWatcher" }
}
