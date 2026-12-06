package com.vix.browser

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.webkit.CookieManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.content.Intent
import android.net.Uri
import java.io.ByteArrayInputStream

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var address: EditText
    private lateinit var pageLabel: TextView
    private lateinit var homeScreen: ScrollView
    private lateinit var browserContent: LinearLayout
    private lateinit var root: LinearLayout
    private val blue = Color.rgb(40, 165, 255)
    private val cyan = Color.rgb(117, 239, 255)
    private val dark = Color.rgb(5, 9, 20)
    private val panel = Color.rgb(11, 20, 38)
    private val line = Color.rgb(25, 48, 78)
    private var incognito = false
    private val prefs by lazy { getSharedPreferences("vix", MODE_PRIVATE) }
    private val homeUrl = "https://www.google.com"

    // Lightweight host-based filter. This is not a replacement for a full filter-list engine.
    private val blockedHosts = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adservice.google.com", "adnxs.com", " تبلیغات.com",
        "adform.net", "taboola.com", "outbrain.com", "popads.net",
        "popcash.net", "adsterra.com", "trafficjunky.com", "ads.yahoo.com"
    )

    private fun adBlockEnabled() = prefs.getBoolean("adblock", true)

    private fun capsule(color: Int = panel, stroke: Int = line, radius: Float = 28f): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius; setStroke(1, stroke) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = dark
        window.navigationBarColor = dark
        buildUi()
        showHome()
    }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(dark)
            setPadding(16, 12, 16, 10)
        }

        val brandRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 8, 12, 8)
            background = capsule()
        }
        val brand = TextView(this).apply {
            text = "V"
            textSize = 24f
            setTextColor(cyan)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 10, 0)
        }
        val brandName = TextView(this).apply {
            text = "VIX"
            textSize = 23f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.12f
        }
        val subtitle = TextView(this).apply {
            text = "  BROWSER"
            textSize = 10f
            setTextColor(blue)
            typeface = Typeface.DEFAULT_BOLD
        }
        brandRow.addView(brand)
        brandRow.addView(brandName)
        brandRow.addView(subtitle)
        val spacer = View(this)
        brandRow.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        brandRow.addView(makeButton("☆", 44) { saveBookmark() })
        brandRow.addView(makeButton("⋮", 44) { showMenu() })
        root.addView(brandRow)

        address = EditText(this).apply {
            hint = "Search or enter a website"
            isSingleLine = true
            textSize = 15f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(133, 154, 184))
            setPadding(16, 4, 12, 4)
            background = capsule(Color.rgb(10, 19, 37), blue, 34f)
            imeOptions = EditorInfo.IME_ACTION_GO
            setCompoundDrawablesWithIntrinsicBounds(android.R.drawable.ic_menu_search, 0, 0, 0)
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_DONE) {
                    navigate(text.toString()); true
                } else false
            }
        }
        root.addView(address, LinearLayout.LayoutParams(-1, 50).apply { bottomMargin = 8 })

        pageLabel = TextView(this).apply {
            text = if (incognito) "INCOGNITO SESSION" else "YOUR SPACE  •  VIX HOME"
            textSize = 10f
            letterSpacing = 0.12f
            setTextColor(blue)
            setPadding(5, 2, 5, 8)
        }
        root.addView(pageLabel)

        homeScreen = buildHomeScreen()
        root.addView(homeScreen, LinearLayout.LayoutParams(-1, 0, 1f))

        browserContent = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        web = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                    val uri = request?.url ?: return null
                    if (request.isForMainFrame || !adBlockEnabled()) return null
                    val host = uri.host?.lowercase() ?: return null
                    val blocked = blockedHosts.any { host == it || host.endsWith(".$it") }
                    return if (blocked) WebResourceResponse(
                        "text/plain", "utf-8", ByteArrayInputStream(ByteArray(0))
                    ) else null
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    address.setText(url ?: "")
                    pageLabel.text = "LOADING PAGE…"
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    address.setText(url ?: "")
                    pageLabel.text = if (adBlockEnabled()) "●  VIX SHIELD ON" else "●  WEB PAGE"
                    homeScreen.visibility = View.GONE
                    browserContent.visibility = View.VISIBLE
                }

                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                    if (request?.isForMainFrame == true) pageLabel.text = "PAGE COULD NOT LOAD"
                }
            }
            webChromeClient = WebChromeClient()
        }
        browserContent.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(browserContent, LinearLayout.LayoutParams(-1, 0, 1f))
        browserContent.visibility = View.GONE

        val nav = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 0)
        }
        nav.addView(makeButton("‹", 0) { if (web.canGoBack()) web.goBack() else showHome() })
        nav.addView(makeButton("›", 0) { if (web.canGoForward()) web.goForward() })
        nav.addView(makeButton("⌂", 0) { showHome() })
        nav.addView(makeButton("↻", 0) { if (browserContent.visibility == View.VISIBLE) web.reload() else showHome() })
        nav.addView(makeButton("＋", 0) { newTab() })
        root.addView(nav)
        setContentView(root)
    }

    private fun buildHomeScreen(): ScrollView {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(10, 22, 10, 22)
        }
        val orb = TextView(this).apply {
            text = "V"
            textSize = 54f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.rgb(9, 35, 72)); setStroke(2, blue) }
            setPadding(28, 12, 28, 12)
        }
        content.addView(orb, LinearLayout.LayoutParams(112, 112).apply { bottomMargin = 18 })
        val title = TextView(this).apply {
            text = "VIX BROWSER"
            textSize = 27f
            letterSpacing = 0.12f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }
        content.addView(title)
        val tagline = TextView(this).apply {
            text = "A faster window to the web."
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(151, 174, 207))
            setPadding(0, 7, 0, 22)
        }
        content.addView(tagline)

        val section = TextView(this).apply {
            text = "QUICK ACCESS"
            textSize = 10f
            letterSpacing = 0.15f
            setTextColor(blue)
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 12)
        }
        content.addView(section)
        val shortcuts = LinearLayout(this).apply { gravity = Gravity.CENTER }
        shortcuts.addView(shortcut("G", "Google") { navigate("google.com") })
        shortcuts.addView(shortcut("▶", "YouTube") { navigate("youtube.com") })
        shortcuts.addView(shortcut("W", "Wikipedia") { navigate("wikipedia.org") })
        shortcuts.addView(shortcut("D", "DuckDuckGo") { navigate("duckduckgo.com") })
        content.addView(shortcuts)

        val shield = TextView(this).apply {
            text = if (incognito) "◉  INCOGNITO IS ON" else if (adBlockEnabled()) "🛡  VIX SHIELD IS ON" else "🛡  VIX SHIELD IS OFF"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(if (adBlockEnabled()) cyan else Color.LTGRAY)
            background = capsule(Color.rgb(10, 26, 48), blue, 28f)
            setPadding(16, 15, 16, 15)
            setOnClickListener { toggleAdBlock(); showHome() }
        }
        content.addView(shield, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = 28
            bottomMargin = 12
        })
        val hint = TextView(this).apply {
            text = "Your web, your way. Tap ⋮ for bookmarks, extensions and settings."
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(105, 128, 160))
        }
        content.addView(hint)
        return ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }
    }

    private fun shortcut(symbol: String, label: String, action: () -> Unit): TextView {
        return TextView(this).apply {
            text = "$symbol\n$label"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = capsule(Color.rgb(10, 20, 39), line, 24f)
            setPadding(8, 16, 8, 16)
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(0, 82, 1f).apply {
                marginStart = 4
                marginEnd = 4
            }
        }
    }

    private fun makeButton(label: String, width: Int, action: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 18f
            setTextColor(Color.WHITE)
            background = capsule(Color.rgb(10, 20, 39), line, 24f)
            isAllCaps = false
            setPadding(5, 0, 5, 0)
            minWidth = 0
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(if (width > 0) width else 0, 46, if (width > 0) 0f else 1f).apply {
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
        homeScreen.visibility = View.GONE
        browserContent.visibility = View.VISIBLE
        web.loadUrl(url)
    }

    private fun showHome() {
        address.setText("")
        pageLabel.text = if (incognito) "INCOGNITO SESSION" else "YOUR SPACE  •  VIX HOME"
        browserContent.visibility = View.GONE
        homeScreen.visibility = View.VISIBLE
    }

    private fun newTab() {
        web.stopLoading()
        web.loadUrl("about:blank")
        showHome()
        Toast.makeText(this, "New start page", Toast.LENGTH_SHORT).show()
    }

    private fun saveBookmark() {
        val url = web.url
        if (url.isNullOrBlank() || url == "about:blank") {
            Toast.makeText(this, "Open a page first", Toast.LENGTH_SHORT).show()
            return
        }
        val old = prefs.getString("bookmarks", "") ?: ""
        val updated = (old.split("\n").filter { it.isNotBlank() } + url).distinct().joinToString("\n")
        prefs.edit().putString("bookmarks", updated).apply()
        Toast.makeText(this, "Bookmark saved", Toast.LENGTH_SHORT).show()
    }

    private fun showMenu() {
        val options = arrayOf(
            if (incognito) "◉   Exit incognito" else "◉   New incognito tab",
            "⌂   Home",
            "☆   Bookmarks",
            "🧩   Extensions",
            if (adBlockEnabled()) "🛡   Ad blocker: ON" else "🛡   Ad blocker: OFF",
            "⚙   Settings",
            "ⓘ   About VIX"
        )
        AlertDialog.Builder(this)
            .setTitle("VIX MENU")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> toggleIncognito()
                    1 -> showHome()
                    2 -> showBookmarks()
                    3 -> showExtensions()
                    4 -> { toggleAdBlock(); showMenu() }
                    5 -> showSettings()
                    6 -> showAbout()
                }
            }
            .setNegativeButton("CLOSE", null)
            .show()
    }

    private fun toggleIncognito() {
        incognito = !incognito
        web.stopLoading()
        web.clearHistory()
        web.clearCache(true)
        web.clearFormData()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        CookieManager.getInstance().setAcceptCookie(!incognito)
        web.settings.cacheMode = if (incognito) android.webkit.WebSettings.LOAD_NO_CACHE else android.webkit.WebSettings.LOAD_DEFAULT
        web.settings.domStorageEnabled = !incognito
        showHome()
        pageLabel.text = if (incognito) "INCOGNITO SESSION" else "YOUR SPACE  •  VIX HOME"
        Toast.makeText(this, if (incognito) "Incognito session started" else "Incognito session closed; session data cleared", Toast.LENGTH_LONG).show()
    }

    private fun toggleAdBlock() {
        val enabled = !adBlockEnabled()
        prefs.edit().putBoolean("adblock", enabled).apply()
        Toast.makeText(this, if (enabled) "VIX Shield enabled" else "VIX Shield disabled", Toast.LENGTH_SHORT).show()
        if (::web.isInitialized) web.reload()
    }

    private fun showExtensions() {
        val status = if (adBlockEnabled()) "ON" else "OFF"
        AlertDialog.Builder(this)
            .setTitle("VIX LAB")
            .setMessage(
                "BUILT-IN\n\n🛡 VIX Shield — $status\nBlocks requests to a small set of known ad and tracker hosts.\n\nCOMING LATER\n\nReader mode\nCustom extension support\n\nNote: Android System WebView cannot install Chrome Web Store extensions like desktop Chrome."
            )
            .setPositiveButton("MANAGE VIX SHIELD") { _, _ -> toggleAdBlock() }
            .setNegativeButton("CLOSE", null)
            .show()
    }

    private fun showSettings() {
        val options = arrayOf(
            if (adBlockEnabled()) "Turn ad blocker OFF" else "Turn ad blocker ON",
            "Clear browsing history",
            "Open start page"
        )
        AlertDialog.Builder(this).setTitle("SETTINGS").setItems(options) { _, which ->
            when (which) {
                0 -> toggleAdBlock()
                1 -> {
                    web.clearHistory()
                    Toast.makeText(this, "History cleared for this WebView session", Toast.LENGTH_SHORT).show()
                }
                2 -> showHome()
            }
        }.setNegativeButton("CLOSE", null).show()
    }

    private fun showAbout() {
        AlertDialog.Builder(this)
            .setTitle("ABOUT VIX")
            .setMessage("VIX Browser 1.1\nA mobile-first browser powered by Android System WebView. Includes a custom start page, bookmarks, a working menu and basic host-based ad blocking.")
            .setPositiveButton("GOT IT", null)
            .show()
    }

    private fun showBookmarks() {
        val items = (prefs.getString("bookmarks", "") ?: "").split("\n").filter { it.isNotBlank() }
        if (items.isEmpty()) {
            Toast.makeText(this, "No bookmarks saved yet", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this).setTitle("BOOKMARKS").setItems(items.toTypedArray()) { _, index ->
            navigate(items[index])
        }.setNegativeButton("CLOSE", null).show()
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        when {
            ::web.isInitialized && browserContent.visibility == View.VISIBLE && web.canGoBack() -> web.goBack()
            ::homeScreen.isInitialized && browserContent.visibility == View.VISIBLE -> showHome()
            else -> super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }
}
