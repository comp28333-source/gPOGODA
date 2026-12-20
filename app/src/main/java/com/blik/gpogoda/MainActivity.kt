package com.blik.gpogoda

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Environment
import android.os.Message
import android.provider.MediaStore
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import org.json.JSONObject
import java.io.File

class MainActivity : FragmentActivity() {

    private var webViewRef: WebView? = null
    private val widgetDebounceHandler = Handler(Looper.getMainLooper())
    private var pendingWidgetRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersive()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val wv = webViewRef
                if (wv != null) {
                    wv.evaluateJavascript(
                        "(function(){var m=document.querySelector('.modal-overlay.open');if(m){m.classList.remove('open');return '1';}return '0';})()"
                    ) { res ->
                        if (res == "\"0\"" || res == "null") {
                            if (wv.canGoBack()) wv.goBack()
                            else {
                                isEnabled = false
                                onBackPressedDispatcher.onBackPressed()
                            }
                        }
                    }
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        setContent {
            val bgColor = remember { Color(0xFF181C23) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .imePadding()
            ) {
                DisposableEffect(Unit) {
                    onDispose {
                        val wv = webViewRef
                        webViewRef = null
                        if (wv != null) {
                            (wv.parent as? ViewGroup)?.removeView(wv)
                            wv.postDelayed({
                                try {
                                    wv.stopLoading()
                                    wv.destroy()
                                } catch (_: Exception) {
                                }
                            }, 160L)
                        }
                    }
                }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        createWebView(bgColor.toArgb()).also { webViewRef = it }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        WeatherWidgetProvider.triggerUpdate(this, fetchNetwork = true)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
    }

    private fun applyImmersive() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(bgArgb: Int): WebView {
        val wv = WebView(this)
        wv.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        wv.setBackgroundColor(bgArgb)

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = false
            useWideViewPort = true
            allowFileAccess = true
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            setSupportMultipleWindows(true)
        }

        wv.addJavascriptInterface(NativeStateBridge(), "_NativeState")
        wv.addJavascriptInterface(AndroidExporterBridge(), "AndroidExporter")
        wv.addJavascriptInterface(AndroidWidgetBridge(), "AndroidWidget")

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase() ?: ""
                if (scheme == "http" || scheme == "https" || scheme == "file") {
                    return false
                }
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                    true
                } catch (_: Exception) {
                    false
                }
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val href = view?.hitTestResult?.extra
                if (!href.isNullOrBlank()) {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(href)))
                    } catch (_: Exception) {
                    }
                    return false
                }
                val tempWv = WebView(this@MainActivity)
                tempWv.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        v: WebView?,
                        req: WebResourceRequest?
                    ): Boolean {
                        req?.url?.let { u ->
                            try {
                                startActivity(Intent(Intent.ACTION_VIEW, u))
                            } catch (_: Exception) {
                            }
                        }
                        tempWv.destroy()
                        return true
                    }
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport
                transport?.webView = tempWv
                resultMsg?.sendToTarget()
                return true
            }
        }

        wv.loadUrl("file:///android_asset/index.html")
        return wv
    }

    inner class NativeStateBridge {
        @JavascriptInterface
        fun getState(key: String): String {
            return AppStorage.getRawState(applicationContext, key)
        }

        @JavascriptInterface
        fun setState(key: String, jsonValue: String) {
            AppStorage.setRawState(applicationContext, key, jsonValue)
            if (key == "city") {
                WeatherWidgetProvider.triggerUpdate(applicationContext, fetchNetwork = true)
            } else if (key == "settings_v2") {
                pendingWidgetRunnable?.let { widgetDebounceHandler.removeCallbacks(it) }
                val r = Runnable {
                    WeatherWidgetProvider.triggerUpdate(applicationContext, fetchNetwork = false)
                }
                pendingWidgetRunnable = r
                widgetDebounceHandler.postDelayed(r, 120L)
            }
        }

        @JavascriptInterface
        fun syncWeatherCache(cityName: String, rawOpenMeteoJson: String) {
            try {
                val wrap = JSONObject().apply {
                    put("cityName", cityName)
                    put("raw", JSONObject(rawOpenMeteoJson))
                }
                AppStorage.saveWidgetWeatherCache(applicationContext, wrap.toString())
                WeatherWidgetProvider.triggerUpdate(applicationContext, fetchNetwork = false)
            } catch (_: Exception) {
            }
        }
    }

    inner class AndroidExporterBridge {
        @JavascriptInterface
        fun saveToDownloads(fileName: String, content: String) {
            runOnUiThread {
                try {
                    val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val values = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                            put(MediaStore.Downloads.MIME_TYPE, "application/json")
                            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                        }
                        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        if (uri != null) {
                            contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(content.toByteArray(Charsets.UTF_8))
                            }
                            Toast.makeText(
                                this@MainActivity,
                                "Сохранено в Загрузки: $safeName",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@runOnUiThread
                        }
                    }
                    val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
                    File(dir, safeName).writeText(content, Charsets.UTF_8)
                    Toast.makeText(
                        this@MainActivity,
                        "Файл сохранён: ${dir.absolutePath}/$safeName",
                        Toast.LENGTH_LONG
                    ).show()
                } catch (e: Exception) {
                    Toast.makeText(
                        this@MainActivity,
                        "Ошибка сохранения: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    inner class AndroidWidgetBridge {
        @JavascriptInterface
        fun isPinSupported(): Boolean {
            val mgr = AppWidgetManager.getInstance(applicationContext)
            return mgr.isRequestPinAppWidgetSupported
        }

        @JavascriptInterface
        fun pinWidget() {
            runOnUiThread {
                val mgr = AppWidgetManager.getInstance(applicationContext)
                val provider = ComponentName(this@MainActivity, WeatherWidgetProvider::class.java)
                if (mgr.isRequestPinAppWidgetSupported) {
                    val pinnedIntent = Intent(this@MainActivity, WeatherWidgetProvider::class.java).apply {
                        action = WeatherWidgetProvider.ACTION_REFRESH_WIDGET
                    }
                    val successPi = PendingIntent.getBroadcast(
                        this@MainActivity,
                        202,
                        pinnedIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val ok = mgr.requestPinAppWidget(provider, null, successPi)
                    if (!ok) {
                        Toast.makeText(
                            this@MainActivity,
                            "Лаунчер отклонил запрос. Добавьте виджет «gPOGODA» через удержание рабочего стола.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        "Удерживайте пустое место на рабочем столе → Виджеты → выберите gPOGODA.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        @JavascriptInterface
        fun refreshWidget() {
            WeatherWidgetProvider.triggerUpdate(applicationContext, fetchNetwork = true)
            runOnUiThread {
                Toast.makeText(this@MainActivity, "Виджет рабочего стола обновлён", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
