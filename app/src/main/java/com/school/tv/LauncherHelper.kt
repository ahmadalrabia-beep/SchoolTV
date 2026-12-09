package com.school.tv

import android.app.AlertDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast
import java.io.DataOutputStream
import java.net.Socket
import kotlin.concurrent.thread

object LauncherHelper {
    fun showAdminMenu(ctx: Context) {
        val options = arrayOf(
            "🏠 تعيين شاشة الفصل كواجهة رئيسية دائمة",
            "🔄 استعادة واجهة النظام الأصلية",
            "⚙️ فتح إعدادات الجهاز (الشبكة وخيارات المطورين)"
        )
        AlertDialog.Builder(ctx)
            .setTitle("لوحة التحكم السريعة — SchoolTV")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> setAsDefaultLauncher(ctx, true)
                    1 -> setAsDefaultLauncher(ctx, false)
                    2 -> try { ctx.startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) {}
                }
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun setAsDefaultLauncher(ctx: Context, enable: Boolean) {
        val pm = ctx.packageManager
        val comp = ComponentName(ctx, MainActivity::class.java)
        pm.setComponentEnabledSetting(
            comp,
            if (enable) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
            PackageManager.DONT_KILL_APP
        )

        thread {
            val cmd = if (enable) {
                "pm disable-user --user 0 com.google.android.tvlauncher; pm disable-user --user 0 com.google.android.apps.tv.launcherx; cmd package set-home-activity com.school.tv/.MainActivity"
            } else {
                "pm enable com.google.android.tvlauncher; pm enable com.google.android.apps.tv.launcherx; cmd package clear-home-activity"
            }
            val ok = tryLocalAdbOrShell(cmd)
            (ctx as? MainActivity)?.runOnUiThread {
                if (ok) {
                    Toast.makeText(ctx, if (enable) "✅ تم تعيين SchoolTV كواجهة رئيسية دائمة!" else "✅ تمت استعادة واجهة النظام الأصلية!", Toast.LENGTH_LONG).show()
                } else {
                    try {
                        ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                    } catch (_: Exception) {
                        Toast.makeText(ctx, "يرجى تفعيل تصحيح أخطاء USB مؤقتاً ثم المحاولة، أو الاختيار من إعدادات التطبيقات الافتراضية.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun tryLocalAdbOrShell(command: String): Boolean {
        try {
            val proc = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            if (proc.waitFor() == 0) return true
        } catch (_: Exception) {}
        return try {
            Socket("127.0.0.1", 5555).use { sock ->
                sock.soTimeout = 1500
                val out = DataOutputStream(sock.getOutputStream())
                out.writeBytes("shell:$command\n")
                out.flush()
            }
            true
        } catch (_: Exception) { false }
    }
}
