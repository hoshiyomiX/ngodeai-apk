package id.ngodeai.apk

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.io.IOException

/**
 * Memasang runtime (rootfs Ubuntu + ngodeai + proot) dari assets ke filesDir.
 *
 * Dua layout aset didukung (dipilih otomatis):
 *  - APK per-ABI  : assets/ubuntu-rootfs.tar.gz, assets/ngodeai, assets/proot (flat)
 *  - APK universal: assets/runtime/<abi>/… (dipilih sesuai Build.SUPPORTED_ABIS,
 *    fallback ke ABI pertama yang tersedia di aset bila ABI perangkat tak ada)
 *
 * Marker `.installed` berisi versi runtime + layout; instalasi diulang bila
 * versi/layout berubah (mis. user pindah dari APK universal ke per-ABI).
 */
object BootstrapManager {

    const val RUNTIME_VERSION = "1"
    private const val MARKER = ".installed"

    fun runtimeDir(ctx: Context): File = File(ctx.filesDir, "runtime")

    /** ABI preferensi perangkat, urut dari yang paling disukai. */
    fun deviceAbis(): List<String> = Build.SUPPORTED_ABIS.toList()

    /**
     * Pilih folder aset runtime yang cocok dengan perangkat.
     * null = assets flat (APK per-ABI) atau tidak ada yang cocok.
     */
    fun pickRuntimeAssetDir(ctx: Context): String? {
        val am = ctx.assets
        val available = try {
            am.list("runtime")?.toList().orEmpty()
        } catch (e: Exception) {
            emptyList()
        }
        if (available.isEmpty()) return null // layout flat / APK per-ABI
        for (abi in deviceAbis()) {
            if (abi in available) return "runtime/$abi"
        }
        // fallback: ABI pertama yang tersedia (dengan peringatan di log)
        Log.w(TAG, "ABI perangkat ${deviceAbis().joinToString()} tidak ada di aset; pakai ${available.first()}")
        return "runtime/${available.first()}"
    }

    /** Buka aset runtime (rootfs/binary) menghormati kedua layout. */
    fun openAsset(ctx: Context, name: String): java.io.InputStream {
        val dir = pickRuntimeAssetDir(ctx)
        val path = if (dir == null) name else "$dir/$name"
        return ctx.assets.open(path)
    }

    fun isInstalled(ctx: Context): Boolean {
        val marker = File(runtimeDir(ctx), MARKER)
        if (!marker.exists()) return false
        return marker.readText().trim() == RUNTIME_VERSION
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
        openAsset(ctx, "ubuntu-rootfs.tar.gz").use {
            TarGz.extract(it, File(dest, "rootfs"))
        }

        // 2. Binary ngodeai + proot (di assets sebagai file mentah)
        for (bin in listOf("ngodeai", "proot")) {
            val out = File(dest, bin).apply { mkdirs(); delete() }
            openAsset(ctx, bin).use { input ->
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
