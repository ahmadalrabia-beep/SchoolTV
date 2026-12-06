package com.school.tv

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.view.Gravity
import android.view.View
import android.widget.TextView
import java.util.Locale

object SchoolTheme {
    private var tts: TextToSpeech? = null

    fun initTTS(context: Context) {
        tts = TextToSpeech(context.applicationContext, { status ->
            if (status == TextToSpeech.SUCCESS) {
                val saLocale = Locale("ar", "SA")
                tts?.language = saLocale
                val bestVoice = tts?.voices
                    ?.filter { it.locale.language == "ar" }
                    ?.sortedWith(
                        compareByDescending<Voice> { it.locale.country == "SA" }
                            .thenByDescending { it.quality }
                            .thenByDescending { it.isNetworkConnectionRequired }
                    )
                    ?.firstOrNull()
                if (bestVoice != null) {
                    tts?.voice = bestVoice
                }
                tts?.setSpeechRate(0.95f)
                tts?.setPitch(1.0f)
            }
        }, "com.google.android.tts")
    }

    fun speakArabic(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "school_msg")
    }

    fun applyLiveGradient(view: View) {
        val colors1 = intArrayOf(Color.parseColor("#0B132B"), Color.parseColor("#1C2541"), Color.parseColor("#0F4C5C"))
        val colors2 = intArrayOf(Color.parseColor("#0F4C5C"), Color.parseColor("#1B4332"), Color.parseColor("#0B132B"))
        val gd = GradientDrawable(GradientDrawable.Orientation.TL_BR, colors1)
        view.background = gd

        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 8000
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { va ->
                val f = va.animatedFraction
                val eval = ArgbEvaluator()
                val c0 = eval.evaluate(f, colors1[0], colors2[0]) as Int
                val c1 = eval.evaluate(f, colors1[1], colors2[1]) as Int
                val c2 = eval.evaluate(f, colors1[2], colors2[2]) as Int
                gd.colors = intArrayOf(c0, c1, c2)
            }
        }
        anim.start()
    }

    fun makeBadge(ctx: Context, text: String, bgHex: String, sizeSp: Float): TextView {
        val gd = GradientDrawable().apply {
            setColor(Color.parseColor(bgHex))
            cornerRadius = 28f
            setStroke(2, Color.parseColor("#38BDF8"))
        }
        return TextView(ctx).apply {
            this.text = text
            textSize = sizeSp
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = gd
            setPadding(45, 16, 45, 16)
        }
    }

    fun createMarqueeBanner(ctx: Context): TextView {
        return TextView(ctx).apply {
            text = "   ✦   أهلاً بكم في مدرسة دار الحكمة الثانوية بالقطيف — العلم نور والعمل ارتقاء — نتمنى لأبنائنا الطلاب يوماً دراسياً حافلاً بالتميز والإبداع   ✦   "
            textSize = 20f
            setTextColor(Color.parseColor("#FDE047"))
            setBackgroundColor(Color.parseColor("#80000000"))
            setPadding(20, 14, 20, 14)
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
            isSelected = true
        }
    }
}
