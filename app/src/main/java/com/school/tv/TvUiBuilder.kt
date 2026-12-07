package com.school.tv

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.media3.ui.PlayerView

data class TvViews(
    val root: FrameLayout, val waitLayout: LinearLayout, val idleLayout: LinearLayout,
    val msgLayout: LinearLayout, val imageView: ImageView, val playerView: PlayerView,
    val ipBannerText: TextView, val classNameText: TextView, val clockText: TextView,
    val dateText: TextView, val statusTipText: TextView, val msgBadge: TextView,
    val msgText: TextView, val timerBox: LinearLayout, val timerText: TextView, val timerBar: ProgressBar
)

object TvUiBuilder {
    fun build(ctx: Context, appVersion: String, savedUrl: String, savedName: String): TvViews {
        val root = FrameLayout(ctx).apply { setBackgroundColor(Color.parseColor("#0B132B")) }

        val waitLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(60, 40, 60, 40)
            visibility = if (savedUrl.isEmpty()) View.VISIBLE else View.GONE
        }
        waitLayout.addView(SchoolTheme.makeBadge(ctx, "نظام البث المدرسي الذكي ($appVersion)", "#0D9488", 22f))
        waitLayout.addView(TextView(ctx).apply { text = "ثانوية دار الحكمة بالقطيف"; textSize = 44f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(0, 30, 0, 15) })
        val ipBanner = SchoolTheme.makeBadge(ctx, "الجهاز: ${TvNetwork.getRealDeviceName(ctx)}\nIP: ${TvNetwork.getDeviceIP()}  |  MAC: ${TvNetwork.getDeviceMac(ctx)}", "#0F172A", 22f)
        waitLayout.addView(ipBanner)
        waitLayout.addView(TextView(ctx).apply { text = "جاري البحث التلقائي والربط مع السيرفر المركزي..."; textSize = 24f; setTextColor(Color.parseColor("#94A3B8")); gravity = Gravity.CENTER; setPadding(0, 30, 0, 0) })
        root.addView(waitLayout)

        val idleLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(50, 40, 50, 40)
            visibility = if (savedUrl.isEmpty()) View.GONE else View.VISIBLE
        }
        val classTitle = SchoolTheme.makeBadge(ctx, "🏫 $savedName", "#0E3A40", 30f)
        val clockTv = TextView(ctx).apply { text = "00:00:00"; textSize = 96f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(0, 25, 0, 5) }
        val dateTv = TextView(ctx).apply { text = ""; textSize = 32f; setTextColor(Color.parseColor("#5EEAD4")); gravity = Gravity.CENTER; setPadding(0, 0, 0, 35) }
        val statusTip = TextView(ctx).apply { text = "● متصل بسيرفر دار الحكمة ($appVersion)"; textSize = 20f; setTextColor(Color.parseColor("#4ADE80")); gravity = Gravity.CENTER }
        idleLayout.addView(classTitle); idleLayout.addView(clockTv); idleLayout.addView(dateTv); idleLayout.addView(statusTip)
        root.addView(idleLayout)

        val msgLayout = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(70, 50, 70, 50); visibility = View.GONE }
        val msgBadge = SchoolTheme.makeBadge(ctx, "📢 تنبيه وارد من إدارة المدرسة", "#DC2626", 26f)
        val msgTv = TextView(ctx).apply { text = ""; textSize = 48f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(0, 40, 0, 20) }
        msgLayout.addView(msgBadge); msgLayout.addView(msgTv)
        root.addView(msgLayout)

        val imgView = ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER; visibility = View.GONE }
        val plrView = PlayerView(ctx).apply { useController = false; visibility = View.GONE }
        root.addView(imgView, FrameLayout.LayoutParams(-1, -1))
        root.addView(plrView, FrameLayout.LayoutParams(-1, -1))

        val timerBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#CC0F172A")); setPadding(30, 14, 30, 14); visibility = View.GONE
        }
        val timerTv = TextView(ctx).apply { text = ""; textSize = 20f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER }
        val timerBar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progress = 100 }
        timerBox.addView(timerTv); timerBox.addView(timerBar, LinearLayout.LayoutParams(-1, 10).apply { topMargin = 6 })
        root.addView(timerBox, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

        return TvViews(root, waitLayout, idleLayout, msgLayout, imgView, plrView, ipBanner, classTitle, clockTv, dateTv, statusTip, msgBadge, msgTv, timerBox, timerTv, timerBar)
    }
}
