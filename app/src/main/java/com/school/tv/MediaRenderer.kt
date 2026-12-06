package com.school.tv

import android.content.Intent
import android.net.Uri
import android.view.View
import android.webkit.WebView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.bumptech.glide.Glide

object MediaRenderer {
    fun render(
        mode: String, content: String, audio: String, serverUrl: String,
        idleLayout: LinearLayout, msgLayout: LinearLayout, msgText: TextView,
        imageView: ImageView, playerView: PlayerView, webView: WebView, player: ExoPlayer?
    ) {
        val ctx = idleLayout.context
        when (mode) {
            "idle" -> idleLayout.visibility = View.VISIBLE
            "text" -> {
                msgText.text = content
                msgLayout.visibility = View.VISIBLE
                if (audio.isNotEmpty()) {
                    playerView.visibility = View.GONE
                    player?.setMediaItem(MediaItem.fromUri("$serverUrl/$audio"))
                    player?.repeatMode = ExoPlayer.REPEAT_MODE_OFF
                    player?.prepare(); player?.play()
                } else {
                    SchoolTheme.speakArabic(content)
                }
            }
            "media" -> {
                val url = "$serverUrl/$content"
                val isAudio = content.endsWith(".mp3", true) || content.endsWith(".wav", true)
                if (content.endsWith(".mp4", true) || isAudio) {
                    playerView.visibility = if (isAudio) View.GONE else View.VISIBLE
                    player?.setMediaItem(MediaItem.fromUri(url))
                    player?.repeatMode = if (isAudio) ExoPlayer.REPEAT_MODE_OFF else ExoPlayer.REPEAT_MODE_ALL
                    player?.prepare(); player?.play()
                    if (isAudio) {
                        msgText.text = "🔊 رسالة صوتية واردة من إدارة مدرسة دار الحكمة"
                        msgLayout.visibility = View.VISIBLE
                    }
                } else {
                    imageView.visibility = View.VISIBLE
                    Glide.with(ctx).load(url).into(imageView)
                }
            }
            "live" -> {
                val cleanUrl = content.trim()
                if (cleanUrl.contains("youtube.com") || cleanUrl.contains("youtu.be")) {
                    idleLayout.visibility = View.VISIBLE
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        }
                        ctx.startActivity(intent)
                    } catch (_: Exception) {}
                } else {
                    val isRadio = cleanUrl.endsWith("#radio")
                    val streamUrl = if (isRadio) cleanUrl.removeSuffix("#radio") else cleanUrl
                    if (isRadio) {
                        playerView.visibility = View.GONE
                        msgText.text = "🎙 إذاعة مدرسية حية الآن\nيرجى الاستماع للتوجيهات الواردة..."
                        msgLayout.visibility = View.VISIBLE
                    } else {
                        playerView.visibility = View.VISIBLE
                    }
                    val liveItem = MediaItem.Builder()
                        .setUri(streamUrl)
                        .setLiveConfiguration(
                            MediaItem.LiveConfiguration.Builder()
                                .setTargetOffsetMs(400)
                                .setMinOffsetMs(200)
                                .setMaxOffsetMs(1000)
                                .setMaxPlaybackSpeed(1.06f)
                                .build()
                        ).build()
                    player?.setMediaItem(liveItem)
                    player?.prepare(); player?.play()
                }
            }
        }
    }
}
