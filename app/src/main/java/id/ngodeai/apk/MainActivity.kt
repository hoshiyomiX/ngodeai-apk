package id.ngodeai.apk

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.appcompat.app.AppCompatActivity

/**
 * Host activity: memuat UI chat (assets/chat/index.html) di WebView dan
 * mengekspos [ChatBridge] ke JavaScript sebagai window.NgodeAI.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var bridge: ChatBridge

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowFileAccessFromFileURLs = true
        }
        webView.webChromeClient = WebChromeClient()

        bridge = ChatBridge(this, webView)
        webView.addJavascriptInterface(bridge, "NgodeAI")
        webView.loadUrl("file:///android_asset/chat/index.html")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (this::bridge.isInitialized) bridge.shutdown()
    }
}
