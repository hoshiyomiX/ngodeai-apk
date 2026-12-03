package id.ngodeai

import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import id.ngodeai.di.AppGraph
import id.ngodeai.ui.AppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // init PALING AWAL (pasang CrashGuard + mulai logcat)
        runCatching { AppGraph.init(this) }
            .onFailure { Log.e("MainActivity", "init gagal: ${it.message}") }
        enableEdgeToEdge()

        // Compose render di-guard: crash saat render → tampil pesan darurat
        // (bukan mati) + crash tetap tercatat via CrashGuard.
        runCatching {
            setContent { AppRoot() }
        }.onFailure { e ->
            Log.e("MainActivity", "setContent gagal", e)
            val tv = TextView(this).apply {
                text = "UI gagal dimuat. Log: /sdcard/ngoding-logcat.txt\n${e.message}"
                setPadding(48, 96, 48, 48)
            }
            setContentView(tv)
        }
    }
}
