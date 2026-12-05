package com.vix.browser

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.content.Intent
import android.net.Uri

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var address: EditText
    private lateinit var pageLabel: TextView
    private var lightMode = false
    private val blue = Color.rgb(40, 165, 255)
    private val dark = Color.rgb(8, 11, 18)
    private val panel = Color.rgb(19, 25, 37)
    private val prefs by lazy { getSharedPreferences("vix", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = dark
        window.navigationBarColor = dark
        buildUi()
        web.loadUrl("https://www.google.com")
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(dark)
            setPadding(14, 12, 14, 8)
        }

        val brandRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 4, 4, 12)
        }
        val brand = TextView(this).apply {
            text = "VIX"
            textSize = 25f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        val subtitle = TextView(this).apply {
            text = "  BROWSER"
            textSize = 11f
            setTextColor(blue)
            typeface = Typeface.DEFAULT_BOLD
        }
        brandRow.addView(brand)
        brandRow.addView(subtitle)
        val spacer = View(this)
        brandRow.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        brandRow.addView(makeButton("☆") { saveBookmark() })
        brandRow.addView(makeButton("⋮") { showMenu() })
        root.addView(brandRow)

        address = EditText(this).apply {
            hint = "Search or enter address"
            isSingleLine = true
            textSize = 15f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(18, 4, 12, 4)
            setBackgroundColor(panel)
            imeOptions = EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_DONE) {
                    navigate(text.toString()); true
                } else false
            }
        }
        root.addView(address, LinearLayout.LayoutParams(-1, 52).apply { bottomMargin = 10 })

        pageLabel = TextView(this).apply {
            text = "READY"
            textSize = 10f
            setTextColor(blue)
            setPadding(5, 0, 5, 8)
        }
        root.addView(pageLabel)

        web = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    address.setText(url ?: "")
                    pageLabel.text = "LOADING"
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    address.setText(url ?: "")
                    pageLabel.text = "●  SECURE WEBVIEW"
                }
                override fun onReceivedError(view: WebView?, request: android.webkit.WebResourceRequest?, error: android.webkit.WebResourceError?) {
                    if (request?.isForMainFrame == true) pageLabel.text = "PAGE COULD NOT LOAD"
                }
            }
            webChromeClient = WebChromeClient()
        }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))

        val nav = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 2)
        }
        nav.addView(makeButton("‹") { if (web.canGoBack()) web.goBack() })
        nav.addView(makeButton("›") { if (web.canGoForward()) web.goForward() })
        nav.addView(makeButton("⌂") { web.loadUrl("https://www.google.com") })
        nav.addView(makeButton("↻") { web.reload() })
        nav.addView(makeButton("＋") { address.setText(""); address.requestFocus() })
        root.addView(nav)
        setContentView(root)
    }

    private fun makeButton(label: String, action: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 19f
            setTextColor(Color.WHITE)
            setBackgroundColor(panel)
            isAllCaps = false
            setPadding(8, 0, 8, 0)
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(0, 46, 1f).apply {
                marginStart = 3
                marginEnd = 3
            }
        }
    }

    private fun navigate(input: String) {
        val value = input.trim()
        if (value.isEmpty()) return
        val url = when {
            value.startsWith("https://") || value.startsWith("http://") -> value
            value.contains(".") && !value.contains(" ") -> "https://$value"
            else -> "https://www.google.com/search?q=" + Uri.encode(value)
        }
        web.loadUrl(url)
    }

    private fun saveBookmark() {
        val url = web.url ?: return
        val old = prefs.getString("bookmarks", "") ?: ""
        val updated = (old.split("\n").filter { it.isNotBlank() } + url).distinct().joinToString("\n")
        prefs.edit().putString("bookmarks", updated).apply()
        Toast.makeText(this, "Bookmark saved", Toast.LENGTH_SHORT).show()
    }

    private fun showMenu() {
        val options = arrayOf("Bookmarks", "Toggle light/dark appearance", "About VIX")
        AlertDialog.Builder(this)
            .setTitle("VIX Browser")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showBookmarks()
                    1 -> {
                        lightMode = !lightMode
                        Toast.makeText(this, if (lightMode) "Light appearance selected for next update" else "Dark appearance selected", Toast.LENGTH_SHORT).show()
                    }
                    2 -> AlertDialog.Builder(this).setTitle("About VIX")
                        .setMessage("VIX Browser 1.0\nPowered by Android System WebView. Desktop Chrome extensions are not supported.")
                        .setPositiveButton("OK", null).show()
                }
            }.show()
    }

    private fun showBookmarks() {
        val items = (prefs.getString("bookmarks", "") ?: "").split("\n").filter { it.isNotBlank() }
        if (items.isEmpty()) {
            Toast.makeText(this, "No bookmarks saved yet", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this).setTitle("Bookmarks").setItems(items.toTypedArray()) { _, index ->
            web.loadUrl(items[index])
        }.setNegativeButton("Close", null).show()
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }
}
