package com.school.tv

import android.app.KeyguardManager
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.*
import android.webkit.WebView
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {
    private val appVersion = "v7.9"
    private lateinit var ui: TvViews
    private var player: ExoPlayer? = null
    private var countDown: CountDownTimer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val renderReceiver = object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) { handleIntent(i) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            try { (getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).requestDismissKeyguard(this, null) } catch (_: Exception) {}
        }
        SchoolTheme.initTTS(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            try { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) } catch (_: Exception) {}
        }
        val svc = Intent(this, MonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc) else startService(svc)

        val prefs = getSharedPreferences("SchoolTV", MODE_PRIVATE)
        val defaultName = TvNetwork.getRealDeviceName(this)
        ui = TvUiBuilder.build(this, appVersion, prefs.getString("serverUrl", "") ?: "", prefs.getString("className", defaultName) ?: defaultName)

        val lowLatencyLoad = DefaultLoadControl.Builder().setBufferDurationsMs(250, 900, 150, 250).build()
        val fastExtractors = DefaultExtractorsFactory().setTsExtractorTimestampSearchBytes(12000)
        player = ExoPlayer.Builder(this).setMediaSourceFactory(DefaultMediaSourceFactory(this, fastExtractors)).setLoadControl(lowLatencyLoad).build()
        ui.playerView.player = player
        setContentView(ui.root)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) registerReceiver(renderReceiver, IntentFilter("com.school.tv.RENDER"), Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(renderReceiver, IntentFilter("com.school.tv.RENDER"))

        TvNetwork.startBindListener(
            onBind = { u, id, n -> prefs.edit().putString("serverUrl", u).putInt("classId", id).putString("className", n).apply(); handler.post { ui.classNameText.text = "🏫 $n"; ui.waitLayout.visibility = View.GONE; ui.idleLayout.visibility = View.VISIBLE } },
            onUnbind = { prefs.edit().clear().apply(); handler.post { countDown?.cancel(); player?.stop(); hideAll(); ui.waitLayout.visibility = View.VISIBLE } }
        )
        startClock(); handleIntent(intent)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_SETTINGS || (keyCode == KeyEvent.KEYCODE_DPAD_CENTER && event?.isLongPress == true)) {
            LauncherHelper.promptAdminLogin(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); handleIntent(intent) }

    private fun handleIntent(i: Intent?) {
        val url = getSharedPreferences("SchoolTV", MODE_PRIVATE).getString("serverUrl", "") ?: ""
        if (url.isEmpty()) { countDown?.cancel(); player?.stop(); hideAll(); ui.waitLayout.visibility = View.VISIBLE; return }
        if (i?.getBooleanExtra("force_render", false) == true) {
            val mode = i.getStringExtra("mode") ?: "idle"
            val dur = i.getIntExtra("duration", 0)
            if (mode == "idle") window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            ui.msgBadge.text = if (mode == "emergency") "🚨 تنبيه طوارئ عاجل من إدارة المدرسة" else "📢 تنبيه وارد من: ${i.getStringExtra("sender") ?: "إدارة المدرسة"}"
            countDown?.cancel(); player?.stop(); hideAll()
            MediaRenderer.render(mode, i.getStringExtra("content") ?: "", i.getStringExtra("audio") ?: "", url, ui.idleLayout, ui.msgLayout, ui.msgText, ui.imageView, ui.playerView, WebView(this), player)
            if (mode != "idle" && mode != "emergency" && dur > 0) startCountdown(dur)
        } else if (ui.waitLayout.visibility == View.VISIBLE) { ui.waitLayout.visibility = View.GONE; ui.idleLayout.visibility = View.VISIBLE }
    }

    private fun startCountdown(seconds: Int) {
        ui.timerBox.visibility = View.VISIBLE; ui.timerBar.max = seconds; ui.timerBar.progress = seconds
        countDown = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(ms: Long) {
                val s = (ms / 1000L).toInt()
                ui.timerText.text = String.format(Locale.US, "⏳ ينتهي العرض تلقائياً خلال: %02d:%02d", s / 60, s % 60)
                ui.timerBar.progress = s
            }
            override fun onFinish() { player?.stop(); hideAll(); ui.idleLayout.visibility = View.VISIBLE; window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        }.start()
    }

    private fun hideAll() { ui.waitLayout.visibility = View.GONE; ui.idleLayout.visibility = View.GONE; ui.msgLayout.visibility = View.GONE; ui.imageView.visibility = View.GONE; ui.playerView.visibility = View.GONE; ui.timerBox.visibility = View.GONE }

    private fun startClock() {
        val tf = SimpleDateFormat("hh:mm:ss a", Locale("ar")); val df = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar"))
        handler.post(object : Runnable {
            override fun run() {
                val prefs = getSharedPreferences("SchoolTV", MODE_PRIVATE)
                val offset = prefs.getLong("timeOffset", 0L)
                val now = Date(System.currentTimeMillis() + offset)
                ui.clockText.text = tf.format(now); ui.dateText.text = df.format(now)
                if ((prefs.getString("serverUrl", "") ?: "").isEmpty()) {
                    ui.ipBannerText.text = "الجهاز: ${TvNetwork.getRealDeviceName(this@MainActivity)}\nIP: ${TvNetwork.getDeviceIP()}  |  MAC: ${TvNetwork.getDeviceMac(this@MainActivity)}"
                    if (ui.waitLayout.visibility != View.VISIBLE) { hideAll(); ui.waitLayout.visibility = View.VISIBLE }
                } else {
                    ui.classNameText.text = "🏫 " + (prefs.getString("lastName", TvNetwork.getRealDeviceName(this@MainActivity)) ?: "")
                    val on = (System.currentTimeMillis() - prefs.getLong("lastOkTime", 0L)) < 35000L
                    ui.statusTipText.text = if (on) "● متصل بسيرفر دار الحكمة ($appVersion)" else "⚠ السيرفر غير متصل — جاري إعادة المحاولة ($appVersion)"
                    ui.statusTipText.setTextColor(Color.parseColor(if (on) "#4ADE80" else "#F87171"))
                }
                handler.postDelayed(this, 1000)
            }
        })
    }

    override fun onDestroy() { countDown?.cancel(); try { unregisterReceiver(renderReceiver) } catch (_: Exception) {}; super.onDestroy(); player?.release() }
}
