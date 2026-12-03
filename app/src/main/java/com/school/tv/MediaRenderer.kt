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
        mode: String, content: String, serverUrl: String,
        idleLayout: LinearLayout, msgLayout: LinearLayout, msgText: TextView,
        imageView: ImageView, playerView: PlayerView, webView: WebView, player: ExoPlayer?
    ) {
        val ctx = idleLayout.context
        when (mode) {
            "idle" -> idleLayout.visibility = View.VISIBLE
            "text" -> {
                msgText.text = content
                msgLayout.visibility = View.VISIBLE
                SchoolTheme.speakArabic(content)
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
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        ctx.startActivity(intent)
                    } catch (_: Exception) {}
                } else {
                    playerView.visibility = View.VISIBLE
                    player?.setMediaItem(MediaItem.fromUri(cleanUrl))
                    player?.prepare(); player?.play()
                }
            }
        }
    }
}
