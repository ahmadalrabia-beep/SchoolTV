package com.school.tv

import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.bumptech.glide.Glide
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private val appVersion = "v3.2"
    private lateinit var waitLayout: LinearLayout
    private lateinit var idleLayout: LinearLayout
    private lateinit var ipBannerText: TextView
    private lateinit var classNameText: TextView
    private lateinit var clockText: TextView
    private lateinit var statusTipText: TextView
    private lateinit var msgText: TextView
    private lateinit var imageView: ImageView
    private lateinit var playerView: PlayerView
    private var player: ExoPlayer? = null

    private val handler = Handler(Looper.getMainLooper())
    private var lastUpdated: Long = -1
    private var serverUrl = ""
    private var classId = 1
    private var savedName = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("SchoolTV", MODE_PRIVATE)
        serverUrl = prefs.getString("serverUrl", "") ?: ""
        classId = prefs.getInt("classId", 1)
        savedName = prefs.getString("className", "فصل رقم $classId") ?: "فصل رقم $classId"

        setupUI()
        TvNetwork.startBindListener(
            onBind = { url, id, name ->
                serverUrl = url; classId = id; savedName = name; lastUpdated = -1
                prefs.edit().putString("serverUrl", url).putInt("classId", id).putString("className", name).apply()
                handler.post { classNameText.text = name; waitLayout.visibility = View.GONE; idleLayout.visibility = View.VISIBLE }
            },
            onUnbind = { resetToWait() }
        )
        startClock()
        startPolling()
    }

    private fun resetToWait() {
        serverUrl = ""
        getSharedPreferences("SchoolTV", MODE_PRIVATE).edit().clear().apply()
        handler.post { player?.stop(); hideAll(); waitLayout.visibility = View.VISIBLE }
    }

    private fun setupUI() {
        val root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#0F172A")) }

        waitLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            visibility = if (serverUrl.isEmpty()) View.VISIBLE else View.GONE
        }
        val titleWait = TextView(this).apply {
            text = "شاشة العرض المدرسية الذكية ($appVersion)\nفي انتظار الربط من غرفة التحكم"
            textSize = 30f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(20, 10, 20, 30)
        }
        ipBannerText = TextView(this).apply {
            text = "IP الشاشة:  " + TvNetwork.getDeviceIP(); textSize = 44f; setTextColor(Color.parseColor("#38BDF8"))
            gravity = Gravity.CENTER; setPadding(50, 20, 50, 20); setBackgroundColor(Color.parseColor("#1E293B"))
        }
        waitLayout.addView(titleWait); waitLayout.addView(ipBannerText)

        idleLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            visibility = if (serverUrl.isNotEmpty()) View.VISIBLE else View.GONE
        }
        classNameText = TextView(this).apply {
            text = savedName; textSize = 38f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(45, 16, 45, 16); setBackgroundColor(Color.parseColor("#2563EB"))
        }
        clockText = TextView(this).apply { textSize = 76f; setTextColor(Color.parseColor("#38BDF8")); gravity = Gravity.CENTER; setPadding(0, 35, 0, 35) }
        statusTipText = TextView(this).apply {
            text = "⏳ جاري التحقق من الاتصال ($appVersion)..."; textSize = 20f; setTextColor(Color.parseColor("#FBBF24"))
            gravity = Gravity.CENTER; setPadding(30, 12, 30, 12); setBackgroundColor(Color.parseColor("#1E293B"))
        }
        idleLayout.addView(classNameText); idleLayout.addView(clockText); idleLayout.addView(statusTipText)

        msgText = TextView(this).apply { textSize = 48f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(60, 60, 60, 60); setBackgroundColor(Color.parseColor("#1E3A8A")); visibility = View.GONE }
        imageView = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setBackgroundColor(Color.BLACK); visibility = View.GONE }
        playerView = PlayerView(this).apply { useController = false; setBackgroundColor(Color.BLACK); visibility = View.GONE }
        player = ExoPlayer.Builder(this).build(); playerView.player = player

        root.addView(waitLayout); root.addView(idleLayout); root.addView(msgText); root.addView(imageView); root.addView(playerView)
        setContentView(root)
    }

    private fun hideAll() { waitLayout.visibility = View.GONE; idleLayout.visibility = View.GONE; msgText.visibility = View.GONE; imageView.visibility = View.GONE; playerView.visibility = View.GONE }

    private fun startClock() {
        val sdf = SimpleDateFormat("hh:mm:ss a", Locale("ar"))
        handler.post(object : Runnable {
            override fun run() {
                clockText.text = sdf.format(Date())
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
                                classNameText.text = cname
                                statusTipText.text = "● متصل بالسيرفر بنجاح ($appVersion) — بانتظار الإرسال..."
                                statusTipText.setTextColor(Color.parseColor("#4ADE80"))
                                if (updated != lastUpdated) { lastUpdated = updated; render(obj.getString("mode"), obj.getString("content")) }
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

    private fun render(mode: String, content: String) {
        player?.stop(); hideAll()
        when (mode) {
            "idle" -> idleLayout.visibility = View.VISIBLE
            "text" -> { msgText.text = content; msgText.visibility = View.VISIBLE }
            "media" -> {
                val url = "$serverUrl/$content"
                if (content.endsWith(".mp4", true)) {
                    playerView.visibility = View.VISIBLE; player?.setMediaItem(MediaItem.fromUri(url)); player?.repeatMode = ExoPlayer.REPEAT_MODE_ALL; player?.prepare(); player?.play()
                } else { imageView.visibility = View.VISIBLE; Glide.with(this).load(url).into(imageView) }
            }
            "live" -> { playerView.visibility = View.VISIBLE; player?.setMediaItem(MediaItem.fromUri(content)); player?.prepare(); player?.play() }
        }
    }

    override fun onDestroy() { super.onDestroy(); player?.release() }
}
