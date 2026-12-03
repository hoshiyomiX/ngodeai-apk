package id.ngodeai

import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import id.ngodeai.di.AppGraph
import id.ngodeai.engine.AppLog
import id.ngodeai.ui.AppRoot

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        AppLog.i("MainActivity", "onCreate mulai")           // breadcrumb paling awal
        super.onCreate(savedInstanceState)
        runCatching { AppGraph.init(this) }
            .onFailure { AppLog.e("MainActivity", "AppGraph.init gagal", it) }
        enableEdgeToEdge()
        AppLog.i("MainActivity", "setContent mulai")

        runCatching { setContent { AppRoot() } }
            .onFailure { e ->
                AppLog.e("MainActivity", "setContent gagal", e)
                val tv = TextView(this).apply {
                    text = "UI gagal dimuat — log tersimpan otomatis.\n" +
                        "Lihat: Android/data/id.ngodeai.apk/files/ngoding-logcat.txt\n" +
                        "Penyebab: ${e.message}"
                    setPadding(48, 96, 48, 48)
                }
                setContentView(tv)
            }
        AppLog.i("MainActivity", "onCreate selesai")
    }
}
