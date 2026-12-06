package com.vix.browser

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.net.Uri
import android.widget.*
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

class MainActivity : Activity() {
    private val bg = Color.rgb(4, 8, 18)
    private val panel = Color.rgb(10, 19, 36)
    private val panel2 = Color.rgb(13, 27, 49)
    private val blue = Color.rgb(35, 145, 255)
    private val cyan = Color.rgb(100, 230, 255)
    private val muted = Color.rgb(145, 165, 195)
    private val prefs by lazy { getSharedPreferences("vix", MODE_PRIVATE) }
    private lateinit var root: LinearLayout
    private lateinit var address: EditText
    private lateinit var stage: FrameLayout
    private lateinit var homeView: ScrollView
    private lateinit var tabStrip: LinearLayout
    private lateinit var tabScroll: HorizontalScrollView
    private lateinit var backBtn: TextView
    private lateinit var forwardBtn: TextView
    private lateinit var reloadBtn: TextView
    private val tabs = mutableListOf<Tab>()
    private var active = 0
    private var incognito = false
    private val blocked = setOf("doubleclick.net","googlesyndication.com","googleadservices.com","adservice.google.com","adnxs.com","adform.net","taboola.com","outbrain.com","popads.net","popcash.net","adsterra.com")

    private data class Tab(val web: WebView, var title: String = "New tab", var url: String = "", var isHome: Boolean = true)

    private fun shape(color: Int, stroke: Int = Color.rgb(28,52,83), radius: Float = 28f) =
        GradientDrawable().apply { setColor(color); cornerRadius = radius; setStroke(1, stroke) }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        buildShell()
        addTab()
    }

    private fun buildShell() {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(dp(12),dp(8),dp(12),dp(8)) }
        val brand = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(6),dp(3),dp(4),dp(8)) }
        val mark = TextView(this).apply {
            text = "V"; textSize = 22f; gravity = Gravity.CENTER; typeface = Typeface.create("sans-serif-black",Typeface.BOLD)
            setTextColor(cyan); background = shape(Color.rgb(7,34,67),blue,dp(15).toFloat())
        }
        brand.addView(mark, LinearLayout.LayoutParams(dp(38),dp(38)))
        val name = TextView(this).apply { text = "  VIX"; textSize = 21f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE); letterSpacing=.12f }
        brand.addView(name)
        val sub = TextView(this).apply { text = "  BROWSER"; textSize = 9f; setTextColor(blue); typeface=Typeface.DEFAULT_BOLD }
        brand.addView(sub)
        val spacer = View(this); brand.addView(spacer,LinearLayout.LayoutParams(0,1,1f))
        val privateModeButton = TextView(this).apply { text="◉"; textSize=21f; gravity=Gravity.CENTER; setTextColor(if(incognito) cyan else muted); setOnClickListener { togglePrivate() } }
        brand.addView(privateModeButton,LinearLayout.LayoutParams(dp(42),dp(42)))
        val menu = TextView(this).apply { text="☰"; textSize=22f; gravity=Gravity.CENTER; setTextColor(Color.WHITE); setOnClickListener { showVixMenu() } }
        brand.addView(menu,LinearLayout.LayoutParams(dp(42),dp(42)))
        root.addView(brand)

        val toolbar = LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL; background=shape(panel,blue,dp(30).toFloat()); setPadding(dp(8),dp(3),dp(8),dp(3)) }
        backBtn = toolIcon("‹") { goBack() }; toolbar.addView(backBtn,LinearLayout.LayoutParams(dp(34),dp(42)))
        forwardBtn = toolIcon("›") { goForward() }; toolbar.addView(forwardBtn,LinearLayout.LayoutParams(dp(34),dp(42)))
        address = EditText(this).apply {
            hint="Search or enter address"; textSize=14f; singleLine=true; setTextColor(Color.WHITE); setHintTextColor(muted)
            setBackgroundColor(Color.TRANSPARENT); setPadding(dp(5),0,dp(4),0); imeOptions=EditorInfo.IME_ACTION_GO
            setSelectAllOnFocus(false)
            setOnEditorActionListener { _, action, _ -> if(action==EditorInfo.IME_ACTION_GO || action==EditorInfo.IME_ACTION_DONE) { navigate(text.toString()); true } else false }
        }
        toolbar.addView(address,LinearLayout.LayoutParams(0,dp(44),1f))
        reloadBtn = toolIcon("↻") { val t=current(); if(t.isHome) showHome() else t.web.reload() }
        toolbar.addView(reloadBtn,LinearLayout.LayoutParams(dp(38),dp(42)))
        root.addView(toolbar,LinearLayout.LayoutParams(-1,dp(52)).apply { bottomMargin=dp(8) })

        tabScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled=false }
        tabStrip = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        tabScroll.addView(tabStrip)
        root.addView(tabScroll,LinearLayout.LayoutParams(-1,dp(46)).apply { bottomMargin=dp(6) })

        stage = FrameLayout(this)
        root.addView(stage,LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root)
    }

    private fun toolIcon(s:String, action:()->Unit) = TextView(this).apply {
        text=s; textSize=25f; gravity=Gravity.CENTER; setTextColor(Color.WHITE); setOnClickListener { action() }
    }

    private fun current() = tabs[active]

    private fun addTab(url:String?=null) {
        val w=WebView(this)
        w.setBackgroundColor(Color.WHITE)
        w.settings.javaScriptEnabled=true
        w.settings.domStorageEnabled=!incognito
        w.settings.loadsImagesAutomatically=true
        w.settings.javaScriptCanOpenWindowsAutomatically=false
        w.settings.setSupportMultipleWindows(false)
        w.settings.cacheMode=if(incognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        w.webViewClient=object:WebViewClient() {
            override fun shouldInterceptRequest(view:WebView?, request:WebResourceRequest?):WebResourceResponse? {
                if(incognito || !prefs.getBoolean("adblock",true) || request?.isForMainFrame==true) return null
                val host=request?.url?.host?.lowercase() ?: return null
                return if(blocked.any { host==it || host.endsWith(".$it") }) WebResourceResponse("text/plain","utf-8",java.io.ByteArrayInputStream(ByteArray(0))) else null
            }
            override fun onPageStarted(view:WebView?, url:String?, favicon:android.graphics.Bitmap?) {
                val t=tabs.getOrNull(tabs.indexOfFirst { it.web===view }) ?: return
                t.url=url ?: ""; t.isHome=false
                if(tabs.indexOf(t)==active) { address.setText(t.url); updateNav() }
            }
            override fun onPageFinished(view:WebView?, url:String?) {
                val t=tabs.firstOrNull { it.web===view } ?: return
                t.url=url ?: t.url; t.title=view?.title?.take(24)?.ifBlank { "Web page" } ?: "Web page"; t.isHome=false
                if(tabs.indexOf(t)==active) address.setText(t.url)
                renderTabs()
            }
        }
        w.webChromeClient=object:WebChromeClient() {
            override fun onReceivedTitle(view:WebView?, title:String?) {
                val t=tabs.firstOrNull { it.web===view } ?: return
                t.title=title?.take(24)?.ifBlank { "Web page" } ?: "Web page"
                renderTabs()
            }
        }
        val t=Tab(w)
        tabs.add(t); active=tabs.lastIndex
        stage.addView(w,FrameLayout.LayoutParams(-1,-1))
        showHome()
        if(url!=null) navigate(url)
        renderTabs()
    }

    private fun showHome() {
        val t=current(); t.isHome=true; t.url=""; t.title="New tab"
        address.setText("")
        val home=buildHome()
        homeView=home
        stage.removeAllViews()
        stage.addView(home,FrameLayout.LayoutParams(-1,-1))
        t.web.visibility=View.GONE
        updateNav(); renderTabs()
    }

    private fun buildHome():ScrollView {
        val c=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL; setPadding(dp(8),dp(30),dp(8),dp(24)) }
        val emblem=FrameLayout(this).apply { background=shape(Color.rgb(7,31,62),blue,dp(100).toFloat()) }
        val symbol=TextView(this).apply { text=""; gravity=Gravity.CENTER; textSize=46f; setTextColor(cyan) }
        val glyph=TextView(this).apply { text=""; gravity=Gravity.CENTER }
        val v=TextView(this).apply { text="V"; textSize=48f; gravity=Gravity.CENTER; typeface=Typeface.create("sans-serif-black",Typeface.BOLD); setTextColor(cyan) }
        emblem.addView(v,FrameLayout.LayoutParams(-1,-1))
        c.addView(emblem,LinearLayout.LayoutParams(dp(112),dp(112)).apply { bottomMargin=dp(20) })
        val title=TextView(this).apply { text="VIX  BROWSER"; textSize=30f; letterSpacing=.10f; gravity=Gravity.CENTER; typeface=Typeface.create("sans-serif-black",Typeface.BOLD); setTextColor(Color.WHITE) }
        c.addView(title)
        val tagline=TextView(this).apply { text="A faster window to the web."; textSize=14f; gravity=Gravity.CENTER; setTextColor(muted); setPadding(0,dp(8),0,dp(24)) }
        c.addView(tagline)
        val search=EditText(this).apply { hint="Search the web or enter a URL"; singleLine=true; textSize=14f; setTextColor(Color.WHITE); setHintTextColor(muted); setPadding(dp(18),0,dp(18),0); background=shape(panel,blue,dp(28).toFloat()); imeOptions=EditorInfo.IME_ACTION_GO; setOnEditorActionListener { _,a,_ -> if(a==EditorInfo.IME_ACTION_GO){navigate(text.toString());true}else false } }
        c.addView(search,LinearLayout.LayoutParams(-1,dp(54)).apply { bottomMargin=dp(22) })
        val quick=LinearLayout(this).apply { gravity=Gravity.CENTER }
        listOf(Triple("G","Google","google.com"),Triple("▶","YouTube","youtube.com"),Triple("W","Wikipedia","wikipedia.org"),Triple("D","DuckDuckGo","duckduckgo.com")).forEach { (ic,label,url) ->
            val item=TextView(this).apply { text="$ic\n$label"; textSize=11f; gravity=Gravity.CENTER; setTextColor(Color.WHITE); background=shape(panel2,Color.rgb(29,57,91),dp(20).toFloat()); setOnClickListener { navigate(url) } }
            quick.addView(item,LinearLayout.LayoutParams(0,dp(76),1f).apply { marginStart=dp(3); marginEnd=dp(3) })
        }
        c.addView(quick)
        val shield=TextView(this).apply { text=if(incognito) "◉  PRIVATE TAB" else if(prefs.getBoolean("adblock",true)) "✦  VIX SHIELD ACTIVE" else "VIX SHIELD OFF"; textSize=12f; gravity=Gravity.CENTER; setTextColor(cyan); background=shape(panel,Color.rgb(24,64,106),dp(22).toFloat()); setPadding(dp(12),dp(15),dp(12),dp(15)) }
        c.addView(shield,LinearLayout.LayoutParams(-1,dp(48)).apply { topMargin=dp(24) })
        val foot=TextView(this).apply { text="PRIVATE BY DESIGN  •  BUILT FOR YOUR WEB"; textSize=9f; letterSpacing=.12f; gravity=Gravity.CENTER; setTextColor(Color.rgb(88,112,146)); setPadding(0,dp(24),0,0) }
        c.addView(foot)
        return ScrollView(this).apply { isFillViewport=true; addView(c) }
    }

    private fun navigate(raw:String) {
        val q=raw.trim(); if(q.isEmpty()) return
        val url=when {
            q.startsWith("https://") || q.startsWith("http://") -> q
            q.contains(".") && !q.contains(" ") -> "https://$q"
            else -> "https://www.google.com/search?q="+Uri.encode(q)
        }
        val t=current(); t.isHome=false; t.url=url
        address.setText(url)
        t.web.visibility=View.VISIBLE
        stage.removeAllViews(); stage.addView(t.web,FrameLayout.LayoutParams(-1,-1))
        t.web.loadUrl(url); renderTabs(); updateNav()
    }

    private fun renderTabs() {
        if(!::tabStrip.isInitialized) return
        tabStrip.removeAllViews()
        tabs.forEachIndexed { i,t ->
            val chip=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL; background=shape(if(i==active) Color.rgb(14,42,76) else panel,if(i==active) blue else Color.rgb(27,43,65),dp(18).toFloat()); setPadding(dp(10),0,dp(6),0) }
            val label=TextView(this).apply { text=(if(t.isHome) "⌂ " else "◉ ")+t.title.take(16); textSize=11f; setTextColor(if(i==active) Color.WHITE else muted); setOnClickListener { switchTab(i) } }
            chip.addView(label)
            val close=TextView(this).apply { text="×"; textSize=17f; setTextColor(muted); gravity=Gravity.CENTER; setPadding(dp(7),0,dp(2),0); setOnClickListener { closeTab(i) } }
            chip.addView(close)
            tabStrip.addView(chip,LinearLayout.LayoutParams(-2,dp(36)).apply { marginEnd=dp(6) })
        }
        val plus=TextView(this).apply { text="＋"; textSize=22f; gravity=Gravity.CENTER; setTextColor(cyan); background=shape(panel,blue,dp(18).toFloat()); setOnClickListener { addTab() } }
        tabStrip.addView(plus,LinearLayout.LayoutParams(dp(38),dp(36)))
        tabScroll.post { tabScroll.fullScroll(View.FOCUS_RIGHT) }
    }

    private fun switchTab(i:Int) {
        if(i !in tabs.indices) return
        active=i; val t=current(); stage.removeAllViews()
        if(t.isHome) { t.web.visibility=View.GONE; homeView=buildHome(); stage.addView(homeView,FrameLayout.LayoutParams(-1,-1)); address.setText("") }
        else { t.web.visibility=View.VISIBLE; stage.addView(t.web,FrameLayout.LayoutParams(-1,-1)); address.setText(t.url) }
        renderTabs(); updateNav()
    }

    private fun closeTab(i:Int) {
        if(tabs.size==1) { current().web.stopLoading(); current().web.loadUrl("about:blank"); showHome(); return }
        val wasActive=i==active
        val removed=tabs.removeAt(i); removed.web.stopLoading(); removed.web.destroy()
        if(i<active) active--
        if(wasActive) active=(i.coerceAtMost(tabs.lastIndex))
        switchTab(active)
    }

    private fun updateNav() {
        if(!::backBtn.isInitialized) return
        backBtn.alpha=if(!current().isHome && current().web.canGoBack()) 1f else .45f
        forwardBtn.alpha=if(!current().isHome && current().web.canGoForward()) 1f else .45f
    }
    private fun goBack() { val t=current(); if(t.web.canGoBack()) t.web.goBack() else showHome(); updateNav() }
    private fun goForward() { if(current().web.canGoForward()) current().web.goForward(); updateNav() }

    private fun togglePrivate() {
        incognito=!incognito
        if(incognito) {
            CookieManager.getInstance().removeAllCookies(null); CookieManager.getInstance().flush()
            Toast.makeText(this,"Private mode enabled for new tabs",Toast.LENGTH_SHORT).show()
        } else Toast.makeText(this,"Private mode disabled for new tabs",Toast.LENGTH_SHORT).show()
        addTab()
    }

    private fun showVixMenu() {
        val dialog=Dialog(this)
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; background=shape(Color.rgb(7,15,29),Color.rgb(32,91,150),dp(28).toFloat()); setPadding(dp(18),dp(18),dp(18),dp(14)) }
        val head=TextView(this).apply { text="VIX CONTROL CENTER"; textSize=13f; letterSpacing=.12f; typeface=Typeface.DEFAULT_BOLD; setTextColor(cyan); setPadding(dp(5),dp(4),dp(5),dp(16)) }
        box.addView(head)
        val entries=listOf(
            "⌂" to "Home",
            "＋" to "New tab",
            "◉" to if(incognito) "Exit private mode" else "New private tab",
            "☆" to "Bookmarks",
            "✦" to if(prefs.getBoolean("adblock",true)) "VIX Shield  •  ON" else "VIX Shield  •  OFF",
            "⌕" to "Share current page",
            "⚙" to "Settings",
            "ⓘ" to "About VIX"
        )
        entries.forEachIndexed { i,pair ->
            val row=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL; background=shape(panel,Color.rgb(25,45,72),dp(18).toFloat()); setPadding(dp(14),dp(12),dp(12),dp(12)); setOnClickListener {
                dialog.dismiss()
                when(i) {
                    0 -> showHome()
                    1 -> addTab()
                    2 -> togglePrivate()
                    3 -> showBookmarks()
                    4 -> { prefs.edit().putBoolean("adblock",!prefs.getBoolean("adblock",true)).apply(); Toast.makeText(this@MainActivity,"VIX Shield setting changed",Toast.LENGTH_SHORT).show() }
                    5 -> sharePage()
                    6 -> showSettings()
                    7 -> showAbout()
                }
            } }
            val icon=TextView(this).apply { text=pair.first; textSize=19f; setTextColor(cyan); gravity=Gravity.CENTER }
            row.addView(icon,LinearLayout.LayoutParams(dp(38),dp(28)))
            val label=TextView(this).apply { text=pair.second; textSize=14f; setTextColor(Color.WHITE) }
            row.addView(label)
            box.addView(row,LinearLayout.LayoutParams(-1,dp(48)).apply { bottomMargin=dp(7) })
        }
        val close=TextView(this).apply { text="CLOSE"; textSize=11f; gravity=Gravity.CENTER; setTextColor(muted); setPadding(0,dp(10),0,dp(4)); setOnClickListener { dialog.dismiss() } }
        box.addView(close)
        dialog.setContentView(box)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout((resources.displayMetrics.widthPixels*0.90).toInt(),-2)
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout((resources.displayMetrics.widthPixels*0.90).toInt(),-2)
    }

    private fun showBookmarks() {
        val b=prefs.getString("bookmarks","")!!.split("\n").filter { it.isNotBlank() }
        val d=Dialog(this); val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; background=shape(Color.rgb(7,15,29),blue,dp(24).toFloat()); setPadding(dp(18),dp(18),dp(18),dp(18)) }
        box.addView(TextView(this).apply { text="SAVED PAGES"; textSize=14f; setTextColor(cyan); typeface=Typeface.DEFAULT_BOLD; setPadding(0,0,0,dp(12)) })
        if(b.isEmpty()) box.addView(TextView(this).apply { text="No bookmarks yet. Tap ☆ while browsing to save a page."; setTextColor(muted); textSize=13f; setPadding(0,dp(12),0,dp(18)) })
        b.forEach { url -> box.addView(TextView(this).apply { text=url; textSize=12f; setTextColor(Color.WHITE); setPadding(dp(10),dp(12),dp(10),dp(12)); setOnClickListener { d.dismiss(); navigate(url) } }) }
        box.addView(toolIcon("CLOSE") { d.dismiss() })
        d.setContentView(box); d.show(); d.window?.setBackgroundDrawableResource(android.R.color.transparent); d.window?.setLayout((resources.displayMetrics.widthPixels*.9).toInt(),-2)
    }

    private fun showSettings() {
        val d=Dialog(this); val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; background=shape(Color.rgb(7,15,29),blue,dp(24).toFloat()); setPadding(dp(18),dp(18),dp(18),dp(18)) }
        box.addView(TextView(this).apply { text="VIX SETTINGS"; textSize=14f; setTextColor(cyan); typeface=Typeface.DEFAULT_BOLD })
        val toggle=Switch(this).apply { text="Block known ad hosts"; setTextColor(Color.WHITE); isChecked=prefs.getBoolean("adblock",true); setOnCheckedChangeListener { _,v -> prefs.edit().putBoolean("adblock",v).apply() } }
        box.addView(toggle); box.addView(TextView(this).apply { text="Bookmarks and normal browsing data are stored by Android WebView. Private mode uses no cache and disables DOM storage for newly opened private tabs."; textSize=12f; setTextColor(muted); setPadding(0,dp(14),0,dp(14)) })
        box.addView(toolIcon("DONE") { d.dismiss() })
        d.setContentView(box); d.show(); d.window?.setBackgroundDrawableResource(android.R.color.transparent); d.window?.setLayout((resources.displayMetrics.widthPixels*.9).toInt(),-2)
    }

    private fun sharePage() {
        val url=current().url
        if(url.isBlank()) { Toast.makeText(this,"Open a page first",Toast.LENGTH_SHORT).show(); return }
        val i=android.content.Intent(android.content.Intent.ACTION_SEND).apply { type="text/plain"; putExtra(android.content.Intent.EXTRA_TEXT,url) }
        startActivity(android.content.Intent.createChooser(i,"Share with"))
    }

    private fun showAbout() {
        val d=Dialog(this); val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL; background=shape(Color.rgb(7,15,29),blue,dp(24).toFloat()); setPadding(dp(24),dp(24),dp(24),dp(24)) }
        box.addView(TextView(this).apply { text="V"; textSize=42f; typeface=Typeface.DEFAULT_BOLD; setTextColor(cyan) })
        box.addView(TextView(this).apply { text="VIX BROWSER"; textSize=20f; typeface=Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE) })
        box.addView(TextView(this).apply { text="A faster window to the web.\nVersion 2.1 • Capsule edition"; textSize=12f; gravity=Gravity.CENTER; setTextColor(muted); setPadding(0,dp(10),0,dp(20)) })
        box.addView(toolIcon("CLOSE") { d.dismiss() })
        d.setContentView(box); d.show(); d.window?.setBackgroundDrawableResource(android.R.color.transparent); d.window?.setLayout((resources.displayMetrics.widthPixels*.86).toInt(),-2)
    }

    override fun onBackPressed() {
        if(::stage.isInitialized && tabs.isNotEmpty()) {
            val t=current()
            if(!t.isHome && t.web.canGoBack()) t.web.goBack() else if(!t.isHome) showHome() else if(tabs.size>1) closeTab(active) else super.onBackPressed()
        } else super.onBackPressed()
    }

    override fun onDestroy() {
        tabs.forEach { it.web.stopLoading(); it.web.destroy() }
        tabs.clear()
        super.onDestroy()
    }
}
