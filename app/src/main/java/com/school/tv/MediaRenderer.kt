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
        val clean = url.trim()
        return when {
            clean.contains("v=") -> clean.substringAfter("v=").substringBefore("&").substringBefore("#")
            clean.contains("youtu.be/") -> clean.substringAfter("youtu.be/").substringBefore("?").substringBefore("&")
            clean.contains("/live/") -> clean.substringAfter("/live/").substringBefore("?").substringBefore("&")
            clean.contains("/embed/") -> clean.substringAfter("/embed/").substringBefore("?").substringBefore("&")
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
                    val targetUrl = if (vid.isNotEmpty()) "https://youtube.com" else content.trim()
                    webView.settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
                    webView.webChromeClient = object : WebChromeClient() {
                        override fun getDefaultVideoPoster(): Bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                    }
                    webView.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            val js = "setTimeout(function(){ var v=document.querySelector('video'); if(v){ v.muted=false; v.play(); } var fs=document.querySelector('.ytp-fullscreen-button'); if(fs) fs.click(); }, 1800);"
                            view?.evaluateJavascript(js, null)
                        }
                    }
                    webView.visibility = View.VISIBLE
                    webView.loadUrl(targetUrl)
                } else {
                    playerView.visibility = View.VISIBLE
                    player?.setMediaItem(MediaItem.fromUri(content))
                    player?.prepare(); player?.play()
                }
            }
        }
    }
}
