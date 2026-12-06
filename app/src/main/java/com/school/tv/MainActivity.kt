package com.school.tv

import android.content.*
import android.graphics.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.*
import android.webkit.WebView
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {
    private val appVersion = "v6.0"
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
    private val renderReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { handleIntent(i) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) { setShowWhenLocked(true); setTurnScreenOn(true) }
        SchoolTheme.initTTS(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            try { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) } catch (_: Exception) {}
        }
        val svc = Intent(this, MonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc) else startService(svc)

        val prefs = getSharedPreferences("SchoolTV", MODE_PRIVATE)
        setupUI(prefs.getString("serverUrl", "") ?: "", prefs.getString("className", "فصل 1") ?: "فصل 1")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(renderReceiver, IntentFilter("com.school.tv.RENDER"), Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(renderReceiver, IntentFilter("com.school.tv.RENDER"))
        }
        TvNetwork.startBindListener(
            onBind = { u, id, n ->
                prefs.edit().putString("serverUrl", u).putInt("classId", id).putString("className", n).apply()
                handler.post { classNameText.text = "🏫 $n"; waitLayout.visibility = View.GONE; idleLayout.visibility = View.VISIBLE }
            },
            onUnbind = { prefs.edit().clear().apply(); handler.post { player?.stop(); hideAll(); waitLayout.visibility = View.VISIBLE } }
        )
        startClock()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); handleIntent(intent) }

    private fun handleIntent(i: Intent?) {
        val url = getSharedPreferences("SchoolTV", MODE_PRIVATE).getString("serverUrl", "") ?: ""
        if (url.isEmpty()) { player?.stop(); hideAll(); waitLayout.visibility = View.VISIBLE; return }
        if (i?.getBooleanExtra("force_render", false) == true) {
            val mode = i.getStringExtra("mode") ?: "idle"
            msgBadge.text = "📢 تنبيه وارد من: ${i.getStringExtra("sender") ?: "إدارة المدرسة"}"
            if (mode == "idle") window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            player?.stop(); hideAll()
            MediaRenderer.render(mode, i.getStringExtra("content") ?: "", i.getStringExtra("audio") ?: "", url, idleLayout, msgLayout, msgText, imageView, playerView, WebView(this), player)
        } else if (waitLayout.visibility == View.VISIBLE) { waitLayout.visibility = View.GONE; idleLayout.visibility = View.VISIBLE }
    }

    private fun setupUI(serverUrl: String, savedName: String) {
        val root = FrameLayout(this); SchoolTheme.applyLiveGradient(root)
        waitLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; visibility = if (serverUrl.isEmpty()) View.VISIBLE else View.GONE }
        ipBannerText = SchoolTheme.makeBadge(this, "IP الشاشة:  " + TvNetwork.getDeviceIP(), "#0F172A", 38f)
        waitLayout.addView(SchoolTheme.makeBadge(this, "مدرسة دار الحكمة الثانوية بالقطيف ($appVersion)", "#1E3A8A", 24f))
        waitLayout.addView(TextView(this).apply { text = "جاري البحث التلقائي عن سيرفر المدرسة للربط..."; textSize = 24f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(20, 25, 20, 25) })
        waitLayout.addView(ipBannerText)

        idleLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; visibility = if (serverUrl.isNotEmpty()) View.VISIBLE else View.GONE }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(30, 35, 30, 15) }
        classNameText = SchoolTheme.makeBadge(this, "🏫 $savedName", "#047857", 24f)
        top.addView(SchoolTheme.makeBadge(this, "🏫 مدرسة دار الحكمة الثانوية بالقطيف", "#1E3A8A", 22f))
        top.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(25, 1) }); top.addView(classNameText)

        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        clockText = TextView(this).apply { textSize = 84f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setShadowLayer(12f, 0f, 4f, Color.BLACK) }
        dateText = TextView(this).apply { textSize = 24f; setTextColor(Color.parseColor("#BAE6FD")); gravity = Gravity.CENTER; setPadding(0, 10, 0, 25) }
        statusTipText = TextView(this).apply { text = "● متصل بسيرفر دار الحكمة ($appVersion)"; textSize = 18f; setTextColor(Color.parseColor("#4ADE80")); gravity = Gravity.CENTER; setPadding(25, 10, 25, 10) }
        mid.addView(clockText); mid.addView(dateText); mid.addView(statusTipText)
        idleLayout.addView(top); idleLayout.addView(mid); idleLayout.addView(SchoolTheme.createMarqueeBanner(this))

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

    private fun hideAll() { waitLayout.visibility = View.GONE; idleLayout.visibility = View.GONE; msgLayout.visibility = View.GONE; imageView.visibility = View.GONE; playerView.visibility = View.GONE }

    private fun startClock() {
        val tf = SimpleDateFormat("hh:mm:ss a", Locale("ar")); val df = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar"))
        handler.post(object : Runnable {
            override fun run() {
                val now = Date(); clockText.text = tf.format(now); dateText.text = df.format(now)
                val prefs = getSharedPreferences("SchoolTV", MODE_PRIVATE)
                if ((prefs.getString("serverUrl", "") ?: "").isEmpty()) {
                    ipBannerText.text = "IP الشاشة:  " + TvNetwork.getDeviceIP()
                    if (waitLayout.visibility != View.VISIBLE) { hideAll(); waitLayout.visibility = View.VISIBLE }
                } else {
                    classNameText.text = "🏫 " + (prefs.getString("lastName", "فصل") ?: "فصل")
                    val on = (System.currentTimeMillis() - prefs.getLong("lastOkTime", 0L)) < 20000L
                    statusTipText.text = if (on) "● متصل بسيرفر دار الحكمة ($appVersion)" else "⚠ السيرفر غير متصل — جاري إعادة المحاولة ($appVersion)"
                    statusTipText.setTextColor(Color.parseColor(if (on) "#4ADE80" else "#F87171"))
                }
                handler.postDelayed(this, 1000)
            }
        })
    }

    override fun onDestroy() { try { unregisterReceiver(renderReceiver) } catch (_: Exception) {}; super.onDestroy(); player?.release() }
}
