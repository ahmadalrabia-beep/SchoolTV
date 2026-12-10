package com.school.tv

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.media.RingtoneManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.bumptech.glide.Glide
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread

object OverlayPopup {
    private var overlayView: View? = null
    private var player: ExoPlayer? = null
    private var timer: CountDownTimer? = null
    private var slideRunnable: Runnable? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var playCount = 0
    private var targetRepeats = 1

    fun show(ctx: Context, mode: String, content: String, audio: String, duration: Int, sender: String, serverUrl: String, classId: Int = 1) {
        mainHandler.post {
            dismissNow(ctx)
            if (mode == "idle" || mode == "error") return@post
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(ctx)) return@post

            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )

            val root = FrameLayout(ctx).apply { setBackgroundColor(Color.parseColor(if (mode == "emergency") "#7F1D1D" else "#0B132B")) }
            val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(60, 40, 60, 40) }
            val badge = SchoolTheme.makeBadge(ctx, if (mode == "emergency") "🚨 تنبيه طوارئ عاجل من إدارة المدرسة" else "📢 تنبيه وارد من: $sender", "#DC2626", 26f)
            val msgTv = TextView(ctx).apply { text = content; textSize = 46f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(0, 35, 0, 20) }
            box.addView(badge); box.addView(msgTv)
            root.addView(box)

            val imgView = ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER; visibility = View.GONE }
            val plrView = PlayerView(ctx).apply { useController = false; visibility = View.GONE }
            root.addView(imgView, FrameLayout.LayoutParams(-1, -1))
            root.addView(plrView, FrameLayout.LayoutParams(-1, -1))

            var cleanContent = content.trim()
            targetRepeats = 1
            if (cleanContent.contains("#repeat=")) {
                val parts = cleanContent.split("#repeat=")
                cleanContent = parts[0]
                targetRepeats = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            }
            playCount = 0

            val isVideoMedia = mode == "media" && cleanContent.endsWith(".mp4", true)
            val isAudioMedia = mode == "media" && (cleanContent.endsWith(".mp3", true) || cleanContent.endsWith(".wav", true))

            player = ExoPlayer.Builder(ctx).build().also { p ->
                plrView.player = p
                p.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_ENDED) {
                            if (isVideoMedia || isAudioMedia) {
                                playCount++
                                if (playCount < targetRepeats) {
                                    p.seekTo(0)
                                    p.play()
                                } else {
                                    dismiss(ctx)
                                    reportStatus(serverUrl, classId, "idle")
                                }
                            } else if (mode == "text" && duration <= 0) {
                                dismiss(ctx)
                                reportStatus(serverUrl, classId, "idle")
                            }
                        }
                    }
                    override fun onPlayerError(error: PlaybackException) {
                        dismiss(ctx)
                        reportStatus(serverUrl, classId, "error")
                    }
                })
            }
            when (mode) {
                "emergency", "text" -> {
                    if (audio.isNotEmpty() && audio != "chime") {
                        playVideoOrAudio(ctx, "$serverUrl/$audio", false)
                    } else {
                        try {
                            val notifUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                            RingtoneManager.getRingtone(ctx, notifUri)?.play()
                        } catch (_: Exception) {}
                    }
                }
                "media" -> {
                    if (isVideoMedia || isAudioMedia) {
                        val url = "$serverUrl/$cleanContent"
                        box.visibility = if (isAudioMedia) View.VISIBLE else View.GONE
                        if (isAudioMedia) msgTv.text = "🔊 رسالة صوتية واردة من إدارة مدرسة دار الحكمة"
                        plrView.visibility = if (isAudioMedia) View.GONE else View.VISIBLE
                        playVideoOrAudio(ctx, url, false)
                    } else {
                        box.visibility = View.GONE; imgView.visibility = View.VISIBLE
                        val images = cleanContent.split("|").map { it.trim() }.filter { it.isNotEmpty() }
                        if (images.size <= 1) {
                            val url = "$serverUrl/${images.firstOrNull() ?: cleanContent}"
                            thread {
                                val p = MediaCache.getLocalOrDownload(ctx, url)
                                mainHandler.post { Glide.with(ctx).load(if (p.startsWith("/")) File(p) else p).into(imgView) }
                            }
                        } else {
                            var idx = 0
                            val r = object : Runnable {
                                override fun run() {
                                    val imgRel = images[idx % images.size]
                                    idx++
                                    thread {
                                        val p = MediaCache.getLocalOrDownload(ctx, "$serverUrl/$imgRel")
                                        mainHandler.post { Glide.with(ctx).load(if (p.startsWith("/")) File(p) else p).into(imgView) }
                                    }
                                    mainHandler.postDelayed(this, 7000L)
                                }
                            }
                            slideRunnable = r
                            mainHandler.post(r)
                        }
                    }
                }
                "live" -> {
                    val isRadio = cleanContent.endsWith("#radio")
                    val streamUrl = if (isRadio) cleanContent.removeSuffix("#radio") else cleanContent
                    if (isRadio) {
                        msgTv.text = "🎙 إذاعة مدرسية حية الآن\nيرجى الاستماع للتوجيهات الواردة..."
                    } else {
                        box.visibility = View.GONE; plrView.visibility = View.VISIBLE
                    }
                    player?.setMediaItem(MediaItem.fromUri(streamUrl))
                    player?.prepare(); player?.play()
                }
            }

            if (duration > 0 && mode != "emergency" && !isVideoMedia && !isAudioMedia) {
                val timerTv = TextView(ctx).apply { textSize = 20f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setBackgroundColor(Color.parseColor("#CC0F172A")); setPadding(20, 12, 20, 12) }
                root.addView(timerTv, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
                timer = object : CountDownTimer(duration * 1000L, 1000L) {
                    override fun onTick(ms: Long) { val s = (ms / 1000L).toInt(); timerTv.text = String.format(Locale.US, "⏳ ينتهي العرض تلقائياً خلال: %02d:%02d", s / 60, s % 60) }
                    override fun onFinish() { dismiss(ctx); reportStatus(serverUrl, classId, "idle") }
                }.start()
            }

            try { wm.addView(root, params); overlayView = root } catch (_: Exception) {}
        }
    }

    private fun reportStatus(serverUrl: String, classId: Int, newMode: String) {
        thread {
            try {
                val conn = URL("$serverUrl/api/command?target=$classId&mode=$newMode").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"; conn.doOutput = true; conn.connectTimeout = 3000
                conn.outputStream.use { it.write(byteArrayOf()) }
                conn.responseCode
                conn.disconnect()
            } catch (_: Exception) {}
        }
    }

    private fun playVideoOrAudio(ctx: Context, url: String, loop: Boolean) {
        thread {
            val path = MediaCache.getLocalOrDownload(ctx, url)
            val uri = if (path.startsWith("/")) Uri.fromFile(File(path)) else Uri.parse(path)
            mainHandler.post {
                player?.setMediaItem(MediaItem.fromUri(uri))
                player?.repeatMode = if (loop) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
                player?.prepare(); player?.play()
            }
        }
    }

    fun dismiss(ctx: Context) { mainHandler.post { dismissNow(ctx) } }

    private fun dismissNow(ctx: Context) {
        try { slideRunnable?.let { mainHandler.removeCallbacks(it) } } catch (_: Exception) {}
        slideRunnable = null
        try { timer?.cancel() } catch (_: Exception) {}
        timer = null
        try {
            player?.stop()
            player?.clearMediaItems()
            player?.release()
        } catch (_: Exception) {}
        player = null
        try {
            overlayView?.let { v ->
                val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                wm.removeViewImmediate(v)
            }
        } catch (_: Exception) {}
        overlayView = null
    }
}
