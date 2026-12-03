package com.school.tv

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
    fun extractYouTubeId(url: String): String {
        return when {
            url.contains("v=") -> url.substringAfter("v=").substringBefore("&")
            url.contains("youtu.be/") -> url.substringAfter("youtu.be/").substringBefore("?")
            url.contains("/live/") -> url.substringAfter("/live/").substringBefore("?")
            else -> ""
        }
    }

    fun render(
        mode: String, content: String, serverUrl: String,
        idleLayout: LinearLayout, msgLayout: LinearLayout, msgText: TextView,
        imageView: ImageView, playerView: PlayerView, webView: WebView, player: ExoPlayer?
    ) {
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
                    Glide.with(imageView.context).load(url).into(imageView)
                }
            }
            "live" -> {
                if (content.contains("youtube.com") || content.contains("youtu.be")) {
                    val vid = extractYouTubeId(content)
                    val html = "<html><body style='margin:0;background:#000'><iframe width='100%' height='100%' src='https://youtube.com' frameborder='0' allow='autoplay; fullscreen' allowfullscreen></iframe></body></html>"
                    webView.visibility = View.VISIBLE
                    webView.loadDataWithBaseURL("https://youtube.com", html, "text/html", "UTF-8", null)
                } else {
                    playerView.visibility = View.VISIBLE
                    player?.setMediaItem(MediaItem.fromUri(content))
                    player?.prepare(); player?.play()
                }
            }
        }
    }
}
