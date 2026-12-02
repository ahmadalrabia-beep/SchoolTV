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
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var rootLayout: FrameLayout
    private lateinit var waitLayout: LinearLayout
    private lateinit var idleLayout: LinearLayout
    private lateinit var ipBannerText: TextView
    private lateinit var classNameText: TextView
    private lateinit var clockText: TextView
    private lateinit var msgText: TextView
    private lateinit var imageView: ImageView
    private lateinit var playerView: PlayerView
    private var player: ExoPlayer? = null

    private val handler = Handler(Looper.getMainLooper())
    private var lastUpdated: Long = -1
    private var serverUrl = ""
    private var classId = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("SchoolTV", MODE_PRIVATE)
        serverUrl = prefs.getString("serverUrl", "") ?: ""
        classId = prefs.getInt("classId", 1)

        setupUI()
        startAutoBindListener()
        startClock()
        startPolling()
    }

    private fun getDeviceIP(): String {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            for (intf in interfaces) {
                for (addr in intf.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        return addr.hostAddress ?: ""
                    }
                }
            }
        } catch (_: Exception) {}
        return "غير متصل بالشبكة"
    }

    private fun setupUI() {
        rootLayout = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#0F172A")) }

        // شاشة الانتظار التلقائية قبل الربط (تعرض IP الشاشة بخط كبير)
        waitLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0F172A"))
            visibility = if (serverUrl.isEmpty()) View.VISIBLE else View.GONE
        }
        val titleWait = TextView(this).apply {
            text = "شاشة العرض المدرسية الذكية\nفي انتظار الربط من غرفة التحكم"
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(20, 10, 20, 30)
        }
        ipBannerText = TextView(this).apply {
            text = "IP الشاشة:  " + getDeviceIP()
            textSize = 44f
            setTextColor(Color.parseColor("#38BDF8"))
            gravity = Gravity.CENTER
            setPadding(50, 20, 50, 20)
            setBackgroundColor(Color.parseColor("#1E293B"))
        }
        waitLayout.addView(titleWait)
        waitLayout.addView(ipBannerText)

        // شاشة الساعة الهادئة بعد الربط
        idleLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0F172A"))
            visibility = if (serverUrl.isNotEmpty()) View.VISIBLE else View.GONE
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
        idleLayout.addView(classNameText)
        idleLayout.addView(clockText)

        msgText = TextView(this).apply {
            textSize = 48f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(60, 60, 60, 60); setBackgroundColor(Color.parseColor("#1E3A8A")); visibility = View.GONE
        }
        imageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER; setBackgroundColor(Color.BLACK); visibility = View.GONE
        }
        playerView = PlayerView(this).apply {
            useController = false; setBackgroundColor(Color.BLACK); visibility = View.GONE
        }
        player = ExoPlayer.Builder(this).build()
        playerView.player = player

        rootLayout.addView(waitLayout)
        rootLayout.addView(idleLayout)
        rootLayout.addView(msgText)
        rootLayout.addView(imageView)
        rootLayout.addView(playerView)
        setContentView(rootLayout)
    }

    // منفذ استقبال أمر الربط المباشر أو فحص الاكتشاف التلقائي من السيرفر (8890)
    private fun startAutoBindListener() {
        thread {
            try {
                val serverSocket = ServerSocket(8890)
                while (true) {
                    val client = serverSocket.accept()
                    thread {
                        try {
                            val reader = client.getInputStream().bufferedReader()
                            val line = reader.readLine() ?: ""
                            val writer = client.getOutputStream().bufferedWriter()
                            if (line.startsWith("DISCOVER")) {
                                writer.write("SCHOOLTV_READY\n")
                                writer.flush()
                            } else if (line.startsWith("BIND|")) {
                                val parts = line.split("|")
                                if (parts.size >= 3) {
                                    serverUrl = parts[1].trim()
                                    classId = parts[2].trim().toIntOrNull() ?: 1
                                    getSharedPreferences("SchoolTV", MODE_PRIVATE).edit()
                                        .putString("serverUrl", serverUrl)
                                        .putInt("classId", classId)
                                        .apply()
                                    lastUpdated = -1
                                    handler.post {
                                        waitLayout.visibility = View.GONE
                                        idleLayout.visibility = View.VISIBLE
                                    }
                                    writer.write("BOUND_OK\n")
                                    writer.flush()
                                }
                            }
                            client.close()
                        } catch (_: Exception) {}
                    }
                }
            } catch (_: Exception) {}
        }
    }

    private fun startClock() {
        val sdf = SimpleDateFormat("hh:mm:ss a", Locale("ar"))
        handler.post(object : Runnable {
            override fun run() {
                clockText.text = sdf.format(Date())
                if (serverUrl.isEmpty()) ipBannerText.text = "IP الشاشة:  " + getDeviceIP()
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
                        } catch (_: Exception) {}
                    }
                }
                handler.postDelayed(this, 2000)
            }
        })
    }

    private fun renderContent(mode: String, content: String) {
        player?.stop()
        waitLayout.visibility = View.GONE
        idleLayout.visibility = View.GONE
        msgText.visibility = View.GONE
        imageView.visibility = View.GONE
        playerView.visibility = View.GONE

        when (mode) {
            "idle" -> idleLayout.visibility = View.VISIBLE
            "text" -> { msgText.text = content; msgText.visibility = View.VISIBLE }
            "media" -> {
                val fullUrl = "$serverUrl/$content"
                if (content.endsWith(".mp4", true)) {
                    playerView.visibility = View.VISIBLE
                    player?.setMediaItem(MediaItem.fromUri(fullUrl))
                    player?.repeatMode = ExoPlayer.REPEAT_MODE_ALL
                    player?.prepare(); player?.play()
                } else {
                    imageView.visibility = View.VISIBLE
                    Glide.with(this).load(fullUrl).into(imageView)
                }
            }
            "live" -> {
                playerView.visibility = View.VISIBLE
                player?.setMediaItem(MediaItem.fromUri(content))
                player?.prepare(); player?.play()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
    }
}
