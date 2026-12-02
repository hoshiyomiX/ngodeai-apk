package id.ngodeai.apk

import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException

/**
 * Memasang runtime (rootfs Ubuntu + ngodeai + proot) dari assets ke filesDir.
 * Marker `.installed` berisi versi runtime; bila versi assets lebih baru,
 * instalasi diulang.
 */
object BootstrapManager {

    const val RUNTIME_VERSION = "1"
    private const val MARKER = ".installed"

    fun runtimeDir(ctx: Context): File = File(ctx.filesDir, "runtime")

    fun isInstalled(ctx: Context): Boolean {
        val marker = File(runtimeDir(ctx), MARKER)
        return marker.exists() && marker.readText().trim() == RUNTIME_VERSION
    }

    /**
     * Instalasi runtime. Blokir (panggil dari worker thread / ChatBridge).
     * @return pesan ringkas hasil instalasi
     */
    fun install(ctx: Context): String = synchronized(this) {
        if (isInstalled(ctx)) return "runtime sudah terpasang"

        val assets = ctx.assets
        val dest = runtimeDir(ctx)
        dest.deleteRecursively()
        dest.mkdirs()

        // 1. Rootfs Ubuntu
        Log.i(TAG, "mengekstrak rootfs…")
        assets.open("runtime/ubuntu-rootfs.tar.gz").use {
            TarGz.extract(it, File(dest, "rootfs"))
        }

        // 2. Binary ngodeai + proot (di assets sebagai file mentah)
        for (bin in listOf("ngodeai", "proot")) {
            val out = File(dest, bin).apply { mkdirs(); delete() }
            assets.open("runtime/$bin").use { input ->
                out.outputStream().use { input.copyTo(it) }
            }
            require(out.setExecutable(true, false)) { "gagal set exec: $bin" }
        }

        File(dest, MARKER).writeText(RUNTIME_VERSION)
        Log.i(TAG, "runtime terpasang di ${dest.absolutePath}")
        return "runtime terpasang (rootfs ubuntu 24.04 + ngodeai + proot)"
    }

    /** Pastikan struktur rootfs minimum siap sebelum proot dijalankan. */
    @Throws(IOException::class)
    fun ensureRootfsDirs(rootfs: File) {
        for (d in listOf("proc", "dev", "sys", "tmp", "etc")) {
            val f = File(rootfs, d)
            if (!f.exists()) f.mkdirs()
        }
        // /sdcard binding di dalam rootfs
        File(rootfs, "sdcard").let { if (!it.exists()) it.mkdirs() }
    }

    private const val TAG = "BootstrapManager"
}
