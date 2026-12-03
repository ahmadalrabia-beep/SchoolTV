package com.school.tv

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private val appVersion = "v4.1"
    private lateinit var waitLayout: LinearLayout
    private lateinit var idleLayout: LinearLayout
    private lateinit var ipBannerText: TextView
    private lateinit var classNameText: TextView
    private lateinit var clockText: TextView
    private lateinit var dateText: TextView
    private lateinit var statusTipText: TextView
    private lateinit var msgLayout: LinearLayout
    private lateinit var msgText: TextView
    private lateinit var imageView: ImageView
    private lateinit var playerView: PlayerView
    private lateinit var webView: WebView
    private var player: ExoPlayer? = null

    private val handler = Handler(Looper.getMainLooper())
    private var lastUpdated: Long = -1
    private var serverUrl = ""
    private var classId = 1
    private var savedName = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SchoolTheme.initTTS(this)

        val prefs = getSharedPreferences("SchoolTV", MODE_PRIVATE)
        serverUrl = prefs.getString("serverUrl", "") ?: ""
        classId = prefs.getInt("classId", 1)
        savedName = prefs.getString("className", "فصل رقم $classId") ?: "فصل رقم $classId"

        setupUI()

        TvNetwork.startBindListener(
            onBind = { url, id, name -> applyBind(url, id, name) },
            onUnbind = { resetToWait() }
        )

        if (serverUrl.isEmpty()) {
            TvNetwork.autoDiscoverServer { url, id, name -> applyBind(url, id, name) }
        }

        startClock()
        startPolling()
    }

    private fun applyBind(url: String, id: Int, name: String) {
        serverUrl = url
        classId = id
        savedName = name
        lastUpdated = -1
        getSharedPreferences("SchoolTV", MODE_PRIVATE).edit()
            .putString("serverUrl", url)
            .putInt("classId", id)
            .putString("className", name)
            .apply()
        handler.post {
            classNameText.text = name
            waitLayout.visibility = View.GONE
            idleLayout.visibility = View.VISIBLE
        }
    }

    private fun resetToWait() {
        serverUrl = ""
        getSharedPreferences("SchoolTV", MODE_PRIVATE).edit().clear().apply()
        handler.post {
            stopAllMedia()
            hideAll()
            waitLayout.visibility = View.VISIBLE
        }
        TvNetwork.autoDiscoverServer { url, id, name -> applyBind(url, id, name) }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupUI() {
        val root = FrameLayout(this)
        SchoolTheme.applyLiveGradient(root)

        waitLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            visibility = if (serverUrl.isEmpty()) View.VISIBLE else View.GONE
        }
        val schoolHeaderWait = SchoolTheme.makeBadge(this, "مدرسة دار الحكمة الثانوية بالقطيف ($appVersion)", "#1E3A8A", 24f)
        val titleWait = TextView(this).apply {
            text = "جاري البحث التلقائي عن سيرفر المدرسة للربط..."
            textSize = 24f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(20, 25, 20, 25)
        }
        ipBannerText = SchoolTheme.makeBadge(this, "IP الشاشة:  " + TvNetwork.getDeviceIP(), "#0F172A", 38f)
        waitLayout.addView(schoolHeaderWait); waitLayout.addView(titleWait); waitLayout.addView(ipBannerText)

        idleLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            visibility = if (serverUrl.isNotEmpty()) View.VISIBLE else View.GONE
        }
        val topHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(30, 35, 30, 15) }
        val schoolBadge = SchoolTheme.makeBadge(this, "🏫 مدرسة دار الحكمة الثانوية بالقطيف", "#1E3A8A", 22f)
        classNameText = SchoolTheme.makeBadge(this, savedName, "#047857", 24f)
        val spacer = View(this).apply { layoutParams = LinearLayout.LayoutParams(25, 1) }
        topHeader.addView(schoolBadge); topHeader.addView(spacer); topHeader.addView(classNameText)

        val centerBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        clockText = TextView(this).apply { textSize = 84f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setShadowLayer(12f, 0f, 4f, Color.BLACK) }
        dateText = TextView(this).apply { textSize = 24f; setTextColor(Color.parseColor("#BAE6FD")); gravity = Gravity.CENTER; setPadding(0, 10, 0, 25) }
        statusTipText = TextView(this).apply { text = "⏳ جاري الاتصال بالسيرفر المحلي ($appVersion)..."; textSize = 18f; setTextColor(Color.parseColor("#FBBF24")); gravity = Gravity.CENTER; setPadding(25, 10, 25, 10) }
        centerBox.addView(clockText); centerBox.addView(dateText); centerBox.addView(statusTipText)

        idleLayout.addView(topHeader); idleLayout.addView(centerBox); idleLayout.addView(SchoolTheme.createMarqueeBanner(this))

        msgLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; visibility = View.GONE; setPadding(60, 40, 60, 40) }
        SchoolTheme.applyLiveGradient(msgLayout)
        val msgBadge = SchoolTheme.makeBadge(this, "📢 تنبيه هام من إدارة مدرسة دار الحكمة", "#DC2626", 24f)
        msgText = TextView(this).apply { textSize = 46f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(30, 40, 30, 20) }
        msgLayout.addView(msgBadge); msgLayout.addView(msgText)

        imageView = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setBackgroundColor(Color.BLACK); visibility = View.GONE }
        playerView = PlayerView(this).apply { useController = false; setBackgroundColor(Color.BLACK); visibility = View.GONE }
        player = ExoPlayer.Builder(this).build(); playerView.player = player

        webView = WebView(this).apply {
            setBackgroundColor(Color.BLACK); visibility = View.GONE
            settings.javaScriptEnabled = true; settings.domStorageEnabled = true; settings.mediaPlaybackRequiresUserGesture = false
            webViewClient = WebViewClient(); webChromeClient = WebChromeClient()
        }

        root.addView(waitLayout); root.addView(idleLayout); root.addView(msgLayout); root.addView(imageView); root.addView(playerView); root.addView(webView)
        setContentView(root)
    }

    private fun stopAllMedia() { player?.stop(); webView.loadUrl("about:blank") }

    private fun hideAll() {
        waitLayout.visibility = View.GONE; idleLayout.visibility = View.GONE; msgLayout.visibility = View.GONE
        imageView.visibility = View.GONE; playerView.visibility = View.GONE; webView.visibility = View.GONE
    }

    private fun startClock() {
        val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale("ar"))
        val dateFmt = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar"))
        handler.post(object : Runnable {
            override fun run() {
                val now = Date()
                clockText.text = timeFmt.format(now); dateText.text = dateFmt.format(now)
                if (serverUrl.isEmpty()) ipBannerText.text = "IP الشاشة:  " + TvNetwork.getDeviceIP()
                handler.postDelayed(this, 1000)
            }
        })
    }

    private fun startPolling() {
        handler.post(object : Runnable {
            override fun run() {
                if (serverUrl.isNotEmpty()) {
                    thread {
                        try {
                            val res = TvNetwork.fetchStatus("$serverUrl/display.php?class=$classId&check=1")
                            if (res == "UNREGISTERED") { resetToWait(); return@thread }
                            val obj = JSONObject(res)
                            val updated = obj.getLong("updated_at")
                            val cname = obj.getString("name")
                            handler.post {
                                classNameText.text = "🏫 $cname"
                                statusTipText.text = "● متصل بسيرفر دار الحكمة ($appVersion)"
                                statusTipText.setTextColor(Color.parseColor("#4ADE80"))
                                if (updated != lastUpdated) {
                                    lastUpdated = updated; stopAllMedia(); hideAll()
                                    MediaRenderer.render(obj.getString("mode"), obj.getString("content"), serverUrl, idleLayout, msgLayout, msgText, imageView, playerView, webView, player)
                                }
                            }
                        } catch (_: Exception) {
                            handler.post { statusTipText.text = "⚠ تعذر الوصول للسيرفر ($appVersion)"; statusTipText.setTextColor(Color.parseColor("#F87171")) }
                        }
                    }
                }
                handler.postDelayed(this, 2000)
            }
        })
    }

    override fun onDestroy() { super.onDestroy(); player?.release() }
}
