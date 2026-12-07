package com.school.tv

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.media3.ui.PlayerView

class TvViews(
    val root: FrameLayout, val waitLayout: LinearLayout, val idleLayout: LinearLayout,
    val ipBannerText: TextView, val classNameText: TextView, val clockText: TextView,
    val dateText: TextView, val statusTipText: TextView, val msgLayout: LinearLayout,
    val msgBadge: TextView, val msgText: TextView, val imageView: ImageView,
    val playerView: PlayerView, val timerBox: LinearLayout, val timerText: TextView, val timerBar: ProgressBar
)

object TvUiBuilder {
    fun build(ctx: Context, appVersion: String, serverUrl: String, savedName: String): TvViews {
        val root = FrameLayout(ctx); SchoolTheme.applyLiveGradient(root)
        val waitLayout = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; visibility = if (serverUrl.isEmpty()) View.VISIBLE else View.GONE }
               val ipBannerText = SchoolTheme.makeBadge(ctx, "الجهاز: ${TvNetwork.getRealDeviceName(ctx)}\nIP: ${TvNetwork.getDeviceIP()}  |  MAC: ${TvNetwork.getDeviceMac(ctx)}", "#0F172A", 24f)

        waitLayout.addView(SchoolTheme.makeBadge(ctx, "مدرسة دار الحكمة الثانوية بالقطيف ($appVersion)", "#1E3A8A", 24f))
        waitLayout.addView(TextView(ctx).apply { text = "جاري البحث التلقائي عن سيرفر المدرسة للربط..."; textSize = 24f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(20, 25, 20, 25) })
        waitLayout.addView(ipBannerText)

        val idleLayout = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; visibility = if (serverUrl.isNotEmpty()) View.VISIBLE else View.GONE }
        val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(30, 35, 30, 15) }
        val classNameText = SchoolTheme.makeBadge(ctx, "🏫 $savedName", "#047857", 24f)
        top.addView(SchoolTheme.makeBadge(ctx, "🏫 مدرسة دار الحكمة الثانوية بالقطيف", "#1E3A8A", 22f)); top.addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(25, 1) }); top.addView(classNameText)

        val mid = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        val clockText = TextView(ctx).apply { textSize = 84f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setShadowLayer(12f, 0f, 4f, Color.BLACK) }
        val dateText = TextView(ctx).apply { textSize = 24f; setTextColor(Color.parseColor("#BAE6FD")); gravity = Gravity.CENTER; setPadding(0, 10, 0, 25) }
        val statusTipText = TextView(ctx).apply { text = "● متصل بسيرفر دار الحكمة ($appVersion)"; textSize = 18f; setTextColor(Color.parseColor("#4ADE80")); gravity = Gravity.CENTER; setPadding(25, 10, 25, 10) }
        mid.addView(clockText); mid.addView(dateText); mid.addView(statusTipText)
        idleLayout.addView(top); idleLayout.addView(mid); idleLayout.addView(SchoolTheme.createMarqueeBanner(ctx))

        val msgLayout = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; visibility = View.GONE; setPadding(60, 40, 60, 40) }
        SchoolTheme.applyLiveGradient(msgLayout)
        val msgBadge = SchoolTheme.makeBadge(ctx, "📢 تنبيه هام من إدارة مدرسة دار الحكمة", "#DC2626", 24f)
        val msgText = TextView(ctx).apply { textSize = 46f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(30, 40, 30, 20) }
        msgLayout.addView(msgBadge); msgLayout.addView(msgText)

        val imageView = ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setBackgroundColor(Color.BLACK); visibility = View.GONE }
        val playerView = PlayerView(ctx).apply { useController = false; setBackgroundColor(Color.BLACK); visibility = View.GONE }

        val pillBg = GradientDrawable().apply { setColor(Color.parseColor("#CC0F172A")); cornerRadius = 32f; setStroke(2, Color.parseColor("#38BDF8")) }
        val timerBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = pillBg; visibility = View.GONE; setPadding(36, 12, 36, 14)
            layoutParams = FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { setMargins(0, 0, 0, 28) }
        }
        val timerText = TextView(ctx).apply { textSize = 18f; setTextColor(Color.parseColor("#FDE047")); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER }
        val timerBar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply { layoutParams = LinearLayout.LayoutParams(360, 12).apply { setMargins(0, 8, 0, 0) } }
        timerBox.addView(timerText); timerBox.addView(timerBar)

        root.addView(waitLayout); root.addView(idleLayout); root.addView(msgLayout); root.addView(imageView); root.addView(playerView); root.addView(timerBox)
        return TvViews(root, waitLayout, idleLayout, ipBannerText, classNameText, clockText, dateText, statusTipText, msgLayout, msgBadge, msgText, imageView, playerView, timerBox, timerText, timerBar)
    }
}
