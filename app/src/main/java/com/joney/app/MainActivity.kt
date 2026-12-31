package com.joney.app

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.view.View
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Joney — J's personal expense tracker.
 * The UI is a single local HTML page (assets/index.html) shown in a WebView.
 * Records live in the page's localStorage on this phone only; the app asks
 * for zero permissions and never touches the network. Export/import go
 * through the system file picker (SAF), so no storage permission is needed.
 */
class MainActivity : Activity() {

    private lateinit var webView: WebView
    private var pendingExportJson: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestHighRefreshRate()

        webView = WebView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.setSupportZoom(false)
            settings.builtInZoomControls = false
            settings.displayZoomControls = false
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = WebView.OVER_SCROLL_NEVER
            // Hardware layer so scrolling and sheet animations can run at
            // the panel's full refresh rate (120 Hz where supported).
            setLayerType(WebView.LAYER_TYPE_HARDWARE, null)
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    applyDynamicColor()
                }
            }
            webChromeClient = WebChromeClient()
            addJavascriptInterface(Bridge(), "AndroidBridge")
        }
        setContentView(webView)
        if (savedInstanceState == null) {
            webView.loadUrl("file:///android_asset/index.html")
        } else {
            webView.restoreState(savedInstanceState)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onResume() {
        super.onResume()
        requestHighRefreshRate()
        // Re-render so "today / this month" totals roll over after midnight,
        // and re-read the system colors in case the wallpaper changed.
        webView.evaluateJavascript("window.refresh && window.refresh()", null)
        applyDynamicColor()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) requestHighRefreshRate()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Light/dark switched while the app is open: re-apply dynamic colors.
        applyDynamicColor()
    }

    /**
     * Dynamic color (Material You): on Android 12+ read the system tonal
     * palettes derived from the wallpaper and hand them to the page as CSS
     * variables. Below Android 12 the page keeps its fixed light/dark
     * palette. Wrapped so a color failure can never stop the app opening.
     */
    private fun applyDynamicColor() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (!::webView.isInitialized) return
        try {
            val dark = (resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

            fun c(id: Int) = getColor(id)
            fun hex(color: Int) = String.format("#%06X", 0xFFFFFF and color)
            fun rgba(color: Int, alpha: Double): String {
                val r = Color.red(color); val g = Color.green(color); val b = Color.blue(color)
                return "rgba($r,$g,$b,$alpha)"
            }

            val bg: Int; val card: Int; val text: Int; val text2: Int; val text3: Int
            val fill: Int; val key: Int; val keyActive: Int; val accent: Int; val onAccent: Int
            if (!dark) {
                bg = c(android.R.color.system_neutral1_50)
                card = c(android.R.color.system_neutral1_0)
                text = c(android.R.color.system_neutral1_900)
                text2 = c(android.R.color.system_neutral2_600)
                text3 = c(android.R.color.system_neutral2_300)
                fill = c(android.R.color.system_neutral2_100)
                key = c(android.R.color.system_neutral1_0)
                keyActive = c(android.R.color.system_neutral2_100)
                accent = c(android.R.color.system_accent1_600)
                onAccent = c(android.R.color.system_accent1_0)
            } else {
                bg = c(android.R.color.system_neutral1_900)
                card = c(android.R.color.system_neutral1_800)
                text = c(android.R.color.system_neutral1_50)
                text2 = c(android.R.color.system_neutral2_300)
                text3 = c(android.R.color.system_neutral2_600)
                fill = c(android.R.color.system_neutral2_800)
                key = c(android.R.color.system_neutral1_800)
                keyActive = c(android.R.color.system_neutral2_700)
                accent = c(android.R.color.system_accent1_200)
                onAccent = c(android.R.color.system_accent1_800)
            }

            // Status / navigation bars follow the page background.
            window.statusBarColor = bg
            window.navigationBarColor = bg
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = if (!dark) {
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            } else {
                0
            }
            webView.setBackgroundColor(bg)

            val colors = JSONObject().apply {
                put("bg", hex(bg)); put("card", hex(card)); put("text", hex(text))
                put("text2", hex(text2)); put("text3", hex(text3))
                put("line", rgba(text, if (dark) 0.18 else 0.10))
                put("accent", hex(accent)); put("onAccent", hex(onAccent))
                put("fill", hex(fill)); put("key", hex(key))
                put("keyActive", hex(keyActive)); put("shadow", rgba(accent, 0.32))
            }
            webView.evaluateJavascript(
                "window.applyDynamicColor && window.applyDynamicColor($colors)", null
            )
        } catch (_: Exception) {
            // Dynamic color is decoration; the fixed palette still works.
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // If the entry sheet is open, back closes it instead of leaving the app.
        webView.evaluateJavascript("window.handleBack ? window.handleBack() : false") { result ->
            if (result != "true") finish()
        }
    }

    /** Prefer the fastest display mode (120 Hz where the panel supports it). */
    private fun requestHighRefreshRate() {
        try {
            @Suppress("DEPRECATION")
            val display = windowManager.defaultDisplay ?: return
            val best = display.supportedModes.maxByOrNull { it.refreshRate } ?: return
            val attrs = window.attributes
            attrs.preferredDisplayModeId = best.modeId
            attrs.preferredRefreshRate = maxOf(120f, best.refreshRate)
            window.attributes = attrs
        } catch (_: Exception) {
            // Refresh-rate preference is best-effort only.
        }
    }

    inner class Bridge {
        /** Page asks to export: open the system "create document" picker. */
        @JavascriptInterface
        fun saveBackup(json: String) {
            runOnUiThread {
                pendingExportJson = json
                val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                    putExtra(Intent.EXTRA_TITLE, "joney-backup-$stamp.json")
                }
                try {
                    @Suppress("DEPRECATION")
                    startActivityForResult(intent, REQ_EXPORT)
                } catch (_: Exception) {
                    toast("打不开文件选择器")
                }
            }
        }

        /** Page asks to import: open the system document picker. */
        @JavascriptInterface
        fun importBackup() {
            runOnUiThread {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(
                        Intent.EXTRA_MIME_TYPES,
                        arrayOf("application/json", "text/plain", "*/*")
                    )
                }
                try {
                    @Suppress("DEPRECATION")
                    startActivityForResult(intent, REQ_IMPORT)
                } catch (_: Exception) {
                    toast("打不开文件选择器")
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        when (requestCode) {
            REQ_EXPORT -> {
                val json = pendingExportJson ?: return
                pendingExportJson = null
                Thread {
                    val ok = try {
                        contentResolver.openOutputStream(uri)?.use {
                            it.write(json.toByteArray(Charsets.UTF_8))
                        }
                        true
                    } catch (_: Exception) {
                        false
                    }
                    runOnUiThread { toast(if (ok) "备份已导出" else "导出失败") }
                }.start()
            }
            REQ_IMPORT -> {
                Thread {
                    val text = try {
                        contentResolver.openInputStream(uri)?.use {
                            it.readBytes().toString(Charsets.UTF_8)
                        }
                    } catch (_: Exception) {
                        null
                    }
                    runOnUiThread {
                        if (text.isNullOrBlank()) {
                            toast("读不到这个文件")
                        } else {
                            // Pass the JSON to the page as a quoted JS string.
                            val quoted = JSONObject.quote(text)
                            webView.evaluateJavascript(
                                "window.onImportData && window.onImportData($quoted)",
                                null
                            )
                        }
                    }
                }.start()
            }
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val REQ_EXPORT = 1001
        private const val REQ_IMPORT = 1002
    }
}
