package id.ngodeai.engine

import android.content.Context
import android.util.Log
import id.ngodeai.data.NgodeConfigWriter
import id.ngodeai.data.model.NgodeSettings
import java.io.File
import java.io.IOException

/**
 * Memasang runtime (rootfs Ubuntu + ngodeai + proot + ripgrep) dari assets.
 * Dipindah dari app/ — logika sama; tambahan v0.3: ripgrep & config 600.
 */
object BootstrapManager {

    const val RUNTIME_VERSION = "2" // v2: + ripgrep (tools grep CLI)
    private const val MARKER = ".installed"

    fun runtimeDir(ctx: Context): File = File(ctx.filesDir, "runtime")

    fun isInstalled(ctx: Context): Boolean {
        val marker = File(runtimeDir(ctx), MARKER)
        return marker.exists() && marker.readText().trim() == RUNTIME_VERSION
    }

    fun install(ctx: Context): String = synchronized(this) {
        if (isInstalled(ctx)) return "runtime sudah terpasang"

        val dest = runtimeDir(ctx)
        dest.deleteRecursively()
        dest.mkdirs()

        Log.i(TAG, "mengekstrak rootfs…")
        openRootfs(ctx).use { TarGz.extract(it, File(dest, "rootfs")) }

        for (bin in listOf("ngodeai", "proot", "rg")) {
            val out = File(dest, bin).apply { mkdirs(); delete() }
            openBinary(ctx, bin).use { input -> out.outputStream().use { input.copyTo(it) } }
            require(out.setExecutable(true, false)) { "gagal set exec: $bin" }
        }

        File(dest, MARKER).writeText(RUNTIME_VERSION)
        Log.i(TAG, "runtime terpasang di ${dest.absolutePath}")
        return "runtime terpasang (rootfs ubuntu + ngodeai + proot + ripgrep)"
    }

    /** Rootfs: AAPT2 bisa rename .tar.gz → .tar saat noCompress; coba keduanya. */
    private fun openRootfs(ctx: Context) = openAssetAny(ctx, listOf("ubuntu-rootfs.tar.gz", "ubuntu-rootfs.tar"))

    /** Binary flat (APK per-ABI) atau di dalam folder runtime/<abi> (universal). */
    private fun openBinary(ctx: Context, name: String) = openAssetAny(ctx, assetCandidates(ctx, name))

    private fun assetCandidates(ctx: Context, name: String): List<String> {
        val dir = pickRuntimeAssetDir(ctx)
        return if (dir == null) listOf(name) else listOf("$dir/$name", name)
    }

    private fun openAssetAny(ctx: Context, paths: List<String>): java.io.InputStream {
        for (p in paths) {
            try { return ctx.assets.open(p) } catch (e: Exception) { /* coba berikutnya */ }
        }
        throw IOException("aset tidak ditemukan: $paths")
    }

    /** null = layout flat (APK per-ABI); selain itu folder runtime/<abi> yang cocok. */
    fun pickRuntimeAssetDir(ctx: Context): String? {
        val available = try { ctx.assets.list("runtime")?.toList().orEmpty() } catch (e: Exception) { emptyList() }
        if (available.isEmpty()) return null
        for (abi in android.os.Build.SUPPORTED_ABIS) {
            if (abi in available) return "runtime/$abi"
        }
        Log.w(TAG, "ABI perangkat tidak ada di aset; pakai ${available.first()}")
        return "runtime/${available.first()}"
    }

    /**
     * Tulis .ngode.json ke data-dir CLI di dalam rootfs (permission 600 —
     * API key tidak lagi lewat env, tertutup dari /proc/<pid>/environ).
     */
    @Throws(IOException::class)
    fun writeCliConfig(ctx: Context, settings: NgodeSettings): Boolean {
        val json = NgodeConfigWriter.build(settings) ?: return false
        val rootfs = File(runtimeDir(ctx), "rootfs")
        val dir = File(rootfs, "root/.ngodeai")
        dir.mkdirs()
        val f = File(dir, ".ngode.json")
        f.writeText(json)
        f.setReadable(true, true)   // owner read
        f.setWritable(true, true)  // owner write
        f.setExecutable(false, false)
        return true
    }

    @Throws(IOException::class)
    fun ensureRootfsDirs(rootfs: File) {
        for (d in listOf("proc", "dev", "sys", "tmp", "etc")) {
            val f = File(rootfs, d)
            if (!f.exists()) f.mkdirs()
        }
        File(rootfs, "sdcard").let { if (!it.exists()) it.mkdirs() }
    }

    private const val TAG = "BootstrapManager"
}
