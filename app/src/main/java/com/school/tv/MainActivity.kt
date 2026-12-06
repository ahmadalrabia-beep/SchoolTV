package com.school.tv

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {

    private val appVersion = "v5.6"
    private lateinit var waitLayout: LinearLayout
    private lateinit var idleLayout: LinearLayout
    private lateinit var ipBannerText: TextView
    private lateinit var classNameText: TextView
    private lateinit var clockText: TextView
    private lateinit var dateText: TextView
    private lateinit var statusTipText: TextView
    private lateinit var msgLayout: LinearLayout
    private lateinit var msgBadge: TextView
    private lateinit var msgText: TextView
    private lateinit var imageView: ImageView
    private lateinit var playerView: PlayerView
    private var player: ExoPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        SchoolTheme.initTTS(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } catch (_: Exception) {}
        }

        val svc = Intent(this, MonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc) else startService(svc)

        val prefs = getSharedPreferences("SchoolTV", MODE_PRIVATE)
        prefs.edit().putLong("lastOkTime", 0L).apply()
        setupUI(prefs.getString("serverUrl", "") ?: "", prefs.getString("className", "فصل 1") ?: "فصل 1")

        TvNetwork.startBindListener(
            onBind = { url, id, name ->
                prefs.edit().putString("serverUrl", url).putInt("classId", id).putString("className", name).apply()
                handler.post { classNameText.text = "🏫 $name"; waitLayout.visibility = View.GONE; idleLayout.visibility = View.VISIBLE }
            },
            onUnbind = {
                prefs.edit().clear().apply()
                handler.post { player?.stop(); hideAll(); waitLayout.visibility = View.VISIBLE }
            }
        )

        if ((prefs.getString("serverUrl", "") ?: "").isEmpty()) {
            TvNetwork.autoDiscoverServer { url, id, name ->
                prefs.edit().putString("serverUrl", url).putInt("classId", id).putString("className", name).apply()
                handler.post { classNameText.text = "🏫 $name"; waitLayout.visibility = View.GONE; idleLayout.visibility = View.VISIBLE }
            }
        }
        startClock()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        if (i?.getBooleanExtra("force_render", false) == true) {
            val serverUrl = getSharedPreferences("SchoolTV", MODE_PRIVATE).getString("serverUrl", "") ?: ""
            val mode = i.getStringExtra("mode") ?: "idle"
            val content = i.getStringExtra("content") ?: ""
            val sender = i.getStringExtra("sender") ?: "إدارة المدرسة"
            msgBadge.text = "📢 تنبيه وارد من: $sender"
            if (mode == "idle") {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            player?.stop(); hideAll()
            MediaRenderer.render(mode, content, serverUrl, idleLayout, msgLayout, msgText, imageView, playerView, WebView(this), player)
        }
    }

    private fun setupUI(serverUrl: String, savedName: String) {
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
        classNameText = SchoolTheme.makeBadge(this, "🏫 $savedName", "#047857", 24f)
        val spacer = View(this).apply { layoutParams = LinearLayout.LayoutParams(25, 1) }
        topHeader.addView(schoolBadge); topHeader.addView(spacer); topHeader.addView(classNameText)

        val centerBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        clockText = TextView(this).apply { textSize = 84f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setShadowLayer(12f, 0f, 4f, Color.BLACK) }
        dateText = TextView(this).apply { textSize = 24f; setTextColor(Color.parseColor("#BAE6FD")); gravity = Gravity.CENTER; setPadding(0, 10, 0, 25) }
        statusTipText = TextView(this).apply { text = "⏳ جاري التحقق من الاتصال بالسيرفر ($appVersion)..."; textSize = 18f; setTextColor(Color.parseColor("#FBBF24")); gravity = Gravity.CENTER; setPadding(25, 10, 25, 10) }
        centerBox.addView(clockText); centerBox.addView(dateText); centerBox.addView(statusTipText)

        idleLayout.addView(topHeader); idleLayout.addView(centerBox); idleLayout.addView(SchoolTheme.createMarqueeBanner(this))

        msgLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; visibility = View.GONE; setPadding(60, 40, 60, 40) }
        SchoolTheme.applyLiveGradient(msgLayout)
        msgBadge = SchoolTheme.makeBadge(this, "📢 تنبيه هام من إدارة مدرسة دار الحكمة", "#DC2626", 24f)
        msgText = TextView(this).apply { textSize = 46f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(30, 40, 30, 20) }
        msgLayout.addView(msgBadge); msgLayout.addView(msgText)

        imageView = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setBackgroundColor(Color.BLACK); visibility = View.GONE }
        playerView = PlayerView(this).apply { useController = false; setBackgroundColor(Color.BLACK); visibility = View.GONE }
        player = ExoPlayer.Builder(this).build(); playerView.player = player

        root.addView(waitLayout); root.addView(idleLayout); root.addView(msgLayout); root.addView(imageView); root.addView(playerView)
        setContentView(root)
    }

    private fun hideAll() {
        waitLayout.visibility = View.GONE; idleLayout.visibility = View.GONE; msgLayout.visibility = View.GONE
        imageView.visibility = View.GONE; playerView.visibility = View.GONE
    }

    private fun startClock() {
        val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale("ar"))
        val dateFmt = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar"))
        handler.post(object : Runnable {
            override fun run() {
                val now = Date()
                clockText.text = timeFmt.format(now); dateText.text = dateFmt.format(now)
                val prefs = getSharedPreferences("SchoolTV", MODE_PRIVATE)
                val url = prefs.getString("serverUrl", "") ?: ""
                if (url.isEmpty()) {
                    ipBannerText.text = "IP الشاشة:  " + TvNetwork.getDeviceIP()
                    if (waitLayout.visibility != View.VISIBLE) { hideAll(); waitLayout.visibility = View.VISIBLE }
                } else {
                    classNameText.text = "🏫 " + (prefs.getString("lastName", "فصل") ?: "فصل")
                    val lastOk = prefs.getLong("lastOkTime", 0L)
                    val on = (System.currentTimeMillis() - lastOk) < 20000L
                    statusTipText.text = if (on) "● متصل بسيرفر دار الحكمة ($appVersion)" else "⚠ السيرفر غير متصل — جاري إعادة المحاولة ($appVersion)"
                    statusTipText.setTextColor(Color.parseColor(if (on) "#4ADE80" else "#F87171"))
                }
                handler.postDelayed(this, 1000)
            }
        })
    }

    override fun onDestroy() { super.onDestroy(); player?.release() }
}
