package com.school.tv

import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.bumptech.glide.Glide
import org.json.JSONObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var rootLayout: FrameLayout
    private lateinit var idleLayout: LinearLayout
    private lateinit var classNameText: TextView
    private lateinit var clockText: TextView
    private lateinit var msgText: TextView
    private lateinit var imageView: ImageView
    private lateinit var playerView: PlayerView
    private var player: ExoPlayer? = null

    private val handler = Handler(Looper.getMainLooper())
    private var lastUpdated: Long = -1
    private var serverUrl = "http://10.5.50"
    private var classId = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("SchoolTV", MODE_PRIVATE)
        serverUrl = prefs.getString("serverUrl", "http://10.5.50") ?: "http://10.5.50"
        classId = prefs.getInt("classId", 1)

        setupUI()

        if (!prefs.contains("classId")) {
            showSetupDialog()
        }

        startClock()
        startPolling()
    }

    private fun setupUI() {
        rootLayout = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#0F172A")) }

        // 1. شاشة الانتظار الهادئة
        idleLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0F172A"))
        }
        classNameText = TextView(this).apply {
            textSize = 36f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(40, 15, 40, 15)
            setBackgroundColor(Color.parseColor("#2563EB"))
        }
        clockText = TextView(this).apply {
            textSize = 72f
            setTextColor(Color.parseColor("#38BDF8"))
            gravity = Gravity.CENTER
            setPadding(0, 30, 0, 20)
        }
        val subText = TextView(this).apply {
            text = "نظام العرض والبث المدرسي الذكي"
            textSize = 22f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
        }
        idleLayout.addView(classNameText)
        idleLayout.addView(clockText)
        idleLayout.addView(subText)

        // 2. شاشة الإعلانات النصية
        msgText = TextView(this).apply {
            textSize = 48f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(60, 60, 60, 60)
            setBackgroundColor(Color.parseColor("#1E3A8A"))
            visibility = View.GONE
        }

        // 3. عارض الصور
        imageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
        }

        // 4. مشغل الفيديو والبث المباشر الأصلي (ExoPlayer)
        playerView = PlayerView(this).apply {
            useController = false
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
        }
        player = ExoPlayer.Builder(this).build()
        playerView.player = player

        rootLayout.addView(idleLayout)
        rootLayout.addView(msgText)
        rootLayout.addView(imageView)
        rootLayout.addView(playerView)
        setContentView(rootLayout)
    }

    private fun startClock() {
        val sdf = SimpleDateFormat("hh:mm:ss a", Locale("ar"))
        handler.post(object : Runnable {
            override fun run() {
                clockText.text = sdf.format(Date())
                handler.postDelayed(this, 1000)
            }
        })
    }

    private fun startPolling() {
        handler.post(object : Runnable {
            override fun run() {
                thread {
                    try {
                        val jsonStr = URL("$serverUrl/display.php?class=$classId&check=1").readText()
                        val obj = JSONObject(jsonStr)
                        val updated = obj.getLong("updated_at")
                        val cname = obj.getString("name")
                        handler.post {
                            classNameText.text = cname
                            if (updated != lastUpdated) {
                                lastUpdated = updated
                                renderContent(obj.getString("mode"), obj.getString("content"))
                            }
                        }
                    } catch (_: Exception) { }
                }
                handler.postDelayed(this, 2000)
            }
        })
    }

    private fun renderContent(mode: String, content: String) {
        player?.stop()
        idleLayout.visibility = View.GONE
        msgText.visibility = View.GONE
        imageView.visibility = View.GONE
        playerView.visibility = View.GONE

        when (mode) {
            "idle" -> idleLayout.visibility = View.VISIBLE
            "text" -> {
                msgText.text = content
                msgText.visibility = View.VISIBLE
            }
            "media" -> {
                val fullUrl = "$serverUrl/$content"
                if (content.endsWith(".mp4", true)) {
                    playerView.visibility = View.VISIBLE
                    player?.setMediaItem(MediaItem.fromUri(fullUrl))
                    player?.repeatMode = ExoPlayer.REPEAT_MODE_ALL
                    player?.prepare()
                    player?.play()
                } else {
                    imageView.visibility = View.VISIBLE
                    Glide.with(this).load(fullUrl).into(imageView)
                }
            }
            "live" -> {
                playerView.visibility = View.VISIBLE
                // استخدام رابط RTSP المباشر فائق السرعة أو HLS
                val streamUrl = if (content.contains(":8889")) {
                    content.replace(":8889", ":8554").replace("http://", "rtsp://")
                } else content
                player?.setMediaItem(MediaItem.fromUri(streamUrl))
                player?.prepare()
                player?.play()
            }
        }
    }

    // الضغط المطول على زر القائمة أو OK لفتح إعدادات الفصل
    override fun onKeyLongPress(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            showSetupDialog()
            return true
        }
        return super.onKeyLongPress(keyCode, event)
    }

    private fun showSetupDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 30, 50, 10)
        }
        val inputServer = EditText(this).apply { setText(serverUrl); hint = "رابط السيرفر" }
        val inputClass = EditText(this).apply { setText(classId.toString()); hint = "رقم الفصل (1 - 25)" }
        layout.addView(TextView(this).apply { text = "عنوان السيرفر:" })
        layout.addView(inputServer)
        layout.addView(TextView(this).apply { text = "رقم الفصل:" })
        layout.addView(inputClass)

        AlertDialog.Builder(this)
            .setTitle("إعدادات شاشة الفصل")
            .setView(layout)
            .setPositiveButton("حفظ") { _, _ ->
                serverUrl = inputServer.text.toString().trim().removeSuffix("/")
                classId = inputClass.text.toString().toIntOrNull() ?: 1
                getSharedPreferences("SchoolTV", MODE_PRIVATE).edit()
                    .putString("serverUrl", serverUrl)
                    .putInt("classId", classId)
                    .apply()
                lastUpdated = -1
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
    }
}
