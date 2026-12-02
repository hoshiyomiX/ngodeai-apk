package id.ngodeai.apk

import android.system.Os
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream

/**
 * Ekstraktor .tar.gz mandiri (tanpa dependensi eksternal) untuk memasang
 * rootfs Ubuntu + binary ke filesDir. Mendukung:
 *  - ustar prefix + GNU longname ('L')
 *  - symlink ('2') dan hardlink ('1')
 *  - mode permission (exec bit penting untuk binary proot/ngodeai)
 */
object TarGz {

    private const val BLOCK = 512L

    fun extract(gzStream: InputStream, destDir: File, onProgress: ((Long) -> Unit)? = null) {
        destDir.mkdirs()
        GZIPInputStream(gzStream, 64 * 1024).use { tar ->
            var longName: String? = null
            var total = 0L
            val header = ByteArray(BLOCK.toInt())

            while (true) {
                if (readFully(tar, header) <= 0) break
                if (header.all { it.toInt() == 0 }) continue // blok kosong / akhir arsip

                var name = readString(header, 0, 100)
                val mode = readOctal(header, 100, 8)
                val size = readOctal(header, 124, 12)
                val typeflag = header[156].toInt().toChar()
                val linkname = readString(header, 157, 100)
                val prefix = readString(header, 345, 155)

                if (prefix.isNotEmpty()) name = "$prefix/$name"
                longName?.let { name = it; longName = null }

                val padded = ((size + BLOCK - 1) / BLOCK) * BLOCK // size dibulatkan ke 512
                val padding = padded - size
                val path = safePath(destDir, name)
if (path == null) {
    skipFully(tar, padded)
    total += size
    onProgress?.invoke(total)
    continue
}

                when (typeflag) {
                    'L' -> { // GNU long name: isi data = nama entri berikutnya
                        val buf = ByteArray(padded.toInt())
                        readFully(tar, buf)
                        longName = readCString(buf, 0)
                    }
                    '5' -> { // direktori
                        path.mkdirs()
                        skipFully(tar, padded)
                    }
                    '2' -> { // symlink
                        path.parentFile?.mkdirs()
                        path.delete()
                        try { Os.symlink(linkname, path.absolutePath) }
                        catch (e: Exception) { path.writeText(linkname) } // fallback, tidak fatal
                        skipFully(tar, padded)
                    }
                    '1' -> { // hardlink
                        val target = safePath(destDir, linkname)
                        path.parentFile?.mkdirs()
                        path.delete()
                        if (target != null && target.exists()) {
                            try { Os.link(target.absolutePath, path.absolutePath) }
                            catch (e: Exception) { target.copyTo(path, overwrite = true) }
                        }
                        skipFully(tar, padded)
                    }
                    '0', '\u0000' -> { // file biasa
                        path.parentFile?.mkdirs()
                        path.outputStream().use { out -> copyN(tar, out, size) }
                        applyMode(path, mode)
                        skipFully(tar, padding)
                    }
                    else -> skipFully(tar, padded)
                }
                total += size
                onProgress?.invoke(total)
            }
        }
    }

    // ---------- helpers ----------

    private fun readFully(input: InputStream, buf: ByteArray): Int {
        var off = 0
        while (off < buf.size) {
            val n = input.read(buf, off, buf.size - off)
            if (n < 0) return if (off == 0) -1 else off
            off += n
        }
        return off
    }

    private fun copyN(input: InputStream, out: OutputStream, count: Long) {
        val buf = ByteArray(64 * 1024)
        var left = count
        while (left > 0) {
            val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
            if (n < 0) break
            out.write(buf, 0, n)
            left -= n
        }
    }

    private fun skipFully(input: InputStream, count: Long) {
        var left = count
        val buf = ByteArray(64 * 1024)
        while (left > 0) {
            val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
            if (n < 0) break
            left -= n
        }
    }

    private fun readString(h: ByteArray, off: Int, len: Int): String {
        var end = off
        val max = off + len
        while (end < max && h[end] != 0.toByte()) end++
        return String(h, off, end - off, Charsets.ISO_8859_1).trim()
    }

    private fun readCString(buf: ByteArray, off: Int): String {
        var end = off
        while (end < buf.size && buf[end] != 0.toByte()) end++
        return String(buf, off, end - off, Charsets.ISO_8859_1)
    }

    private fun readOctal(h: ByteArray, off: Int, len: Int): Long {
        var result = 0L
        for (i in off until off + len) {
            val c = h[i].toInt().toChar()
            if (c in '0'..'7') result = result * 8 + (c - '0')
        }
        return result
    }

    private fun applyMode(f: File, mode: Long) {
        f.setReadable(true, false)
        f.setWritable(true, false)
        if (mode and 0b000111000L != 0L) f.setExecutable(true, false)
    }

    /** Cegah path traversal keluar dari destDir; null = entri tidak aman. */
    private fun safePath(destDir: File, name: String): File? {
        val clean = name.replace(Regex("^\\./"), "").replace(Regex("^/"), "")
        if (clean.isEmpty() || clean.contains("..")) return null
        return File(destDir, clean)
    }
}
