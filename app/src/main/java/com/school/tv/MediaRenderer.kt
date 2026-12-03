package com.school.tv

import android.graphics.Bitmap
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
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
                    webView.settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
                    webView.webChromeClient = object : WebChromeClient() {
                        override fun getDefaultVideoPoster(): Bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                    }
                    webView.webViewClient = WebViewClient()
                    webView.visibility = View.VISIBLE
                    val embedUrl = "https://youtube.com"
                    webView.loadUrl(embedUrl, mapOf("Referer" to "https://youtube.com"))
                } else {
                    playerView.visibility = View.VISIBLE
                    player?.setMediaItem(MediaItem.fromUri(content))
                    player?.prepare(); player?.play()
                }
            }
        }
    }
}
