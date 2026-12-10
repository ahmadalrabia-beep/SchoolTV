package com.school.tv

import android.app.*
import android.content.*
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.*
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.net.URLEncoder
import kotlin.concurrent.thread

class MonitorService : Service() {
    @Volatile private var running = true
    private var lastUpdated: Long = -1
    private var failCount = 0
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var screenWakeLock: PowerManager.WakeLock? = null
    private val screenReceiver = BootReceiver()

    @Suppress("DEPRECATION")
    override fun onCreate() {
        super.onCreate()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SchoolTV::NetworkLock").apply { acquire() }

        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "SchoolTV::WifiLock").apply { acquire() }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel("school_tv", "SchoolTV Service", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
        val notif = NotificationCompat.Builder(this, "school_tv")
            .setContentTitle("مدرسة دار الحكمة الثانوية").setContentText("متصل بسيرفر المدرسة...")
            .setSmallIcon(android.R.drawable.ic_media_play).build()
        startForeground(1, notif)

        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(screenReceiver, screenFilter)

        bringClockToFront()

        val macEncoded = URLEncoder.encode(TvNetwork.getDeviceMac(this), "UTF-8")

        thread {
            while (running) {
                try {
                    val prefs = getSharedPreferences("SchoolTV", MODE_PRIVATE)
                    var serverUrl = prefs.getString("serverUrl", "") ?: ""
                    val classId = prefs.getInt("classId", 1)

                    if (serverUrl.isEmpty()) {
                        TvNetwork.autoDiscoverServer(this) { newUrl, newId, newName ->
                            prefs.edit().putString("serverUrl", newUrl).putInt("classId", newId).putString("className", newName).putLong("lastOkTime", System.currentTimeMillis()).apply()
                            sendBroadcast(Intent("com.school.tv.RENDER").setPackage(packageName))
                        }
                        Thread.sleep(5000); continue
                    }

                    if (!serverUrl.endsWith(":8090")) {
                        serverUrl = "http://" + serverUrl.removePrefix("http://").substringBefore(":") + ":8090"
                        prefs.edit().putString("serverUrl", serverUrl).apply()
                    }
                    val res = TvNetwork.fetchStatus("$serverUrl/display.php?class=$classId&mac=$macEncoded&ver=v8.3&check=1")
                    if (res == "UNREGISTERED") {
                        prefs.edit().clear().apply()
                        OverlayPopup.dismiss(this)
                        releaseScreenAndSource()
                        bringClockToFront()
                    } else {
                        failCount = 0
                        val obj = JSONObject(res)
                        val updated = obj.getLong("updated_at")
                        val mode = obj.getString("mode")
                        val content = obj.getString("content").trim()
                        val audio = obj.optString("audio", "").trim()
                        val duration = obj.optInt("duration", 0)
                        val sender = obj.optString("sender", "إدارة المدرسة")
                        val srvTime = obj.optLong("server_time", System.currentTimeMillis())
                        val offset = srvTime - System.currentTimeMillis()
                        val activeId = obj.getInt("id")

                        prefs.edit()
                            .putInt("classId", activeId)
                            .putString("lastName", obj.getString("name"))
                            .putLong("timeOffset", offset)
                            .putLong("lastOkTime", System.currentTimeMillis())
                            .apply()

                        if (updated != lastUpdated) {
                            lastUpdated = updated
                            if (mode == "update_apk") {
                                OverlayPopup.dismiss(this)
                                AppUpdater.downloadAndInstall(this, "$serverUrl/$content")
                            } else if (mode == "idle" || mode == "error") {
                                OverlayPopup.dismiss(this)
                                releaseScreenAndSource()
                                bringClockToFront()
                            } else {
                                wakeUpAndGrabSource()
                                if (mode == "live" && (content.contains("youtube.com") || content.contains("youtu.be"))) {
                                    OverlayPopup.dismiss(this)
                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(content)).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_CLEAR_TASK) })
                                } else {
                                    OverlayPopup.show(this, mode, content, audio, duration, sender, serverUrl, activeId)
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    if (++failCount >= 10) {
                        failCount = 0
                        val prefs = getSharedPreferences("SchoolTV", MODE_PRIVATE)
                        TvNetwork.autoDiscoverServer(this) { u, id, n -> prefs.edit().putString("serverUrl", u).putInt("classId", id).putString("className", n).apply() }
                    }
                }
                Thread.sleep(500)
            }
        }
    }

    private fun bringClockToFront() {
        try {
            val showIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra("force_render", true); putExtra("mode", "idle"); putExtra("content", "")
            }
            startActivity(showIntent)
            sendBroadcast(Intent("com.school.tv.RENDER").apply {
                setPackage(packageName); putExtra("force_render", true); putExtra("mode", "idle"); putExtra("content", "")
            })
        } catch (_: Exception) {}
    }

    @Suppress("DEPRECATION")
    private fun wakeUpAndGrabSource() {
        try {
            if (screenWakeLock?.isHeld != true) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                screenWakeLock = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE, "SchoolTV::ActiveAlert")
                screenWakeLock?.acquire()
            }
        } catch (_: Exception) {}
        try { sendBroadcast(Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)) } catch (_: Exception) {}
        try {
            val hdmiMgr = getSystemService("hdmi_control")
            if (hdmiMgr != null) {
                val playbackClient = hdmiMgr.javaClass.getMethod("getPlaybackClient").invoke(hdmiMgr)
                if (playbackClient != null) {
                    val cbClass = Class.forName("android.hardware.hdmi.HdmiPlaybackClient\$OneTouchPlayCallback")
                    val proxy = java.lang.reflect.Proxy.newProxyInstance(cbClass.classLoader, arrayOf(cbClass)) { _, _, _ -> null }
                    playbackClient.javaClass.getMethod("oneTouchPlay", cbClass).invoke(playbackClient, proxy)
                    try {
                        playbackClient.javaClass.getMethod("sendKeyEvent", Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
                            .invoke(playbackClient, KeyEvent.KEYCODE_TV_INPUT_HDMI_1, true)
                        playbackClient.javaClass.getMethod("sendKeyEvent", Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
                            .invoke(playbackClient, KeyEvent.KEYCODE_TV_INPUT_HDMI_1, false)
                    } catch (_: Exception) {}
                }
            }
        } catch (_: Exception) {}
    }

    private fun releaseScreenAndSource() {
        try {
            if (screenWakeLock?.isHeld == true) screenWakeLock?.release()
            screenWakeLock = null
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        running = false
        try { unregisterReceiver(screenReceiver) } catch (_: Exception) {}
        releaseScreenAndSource()
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) {}
        try { if (wifiLock?.isHeld == true) wifiLock?.release() } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
