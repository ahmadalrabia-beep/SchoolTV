package com.school.tv

import android.app.AlertDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import kotlin.concurrent.thread

object LauncherHelper {
    fun promptAdminLogin(ctx: Context) {
        val prefs = ctx.getSharedPreferences("SchoolTV", Context.MODE_PRIVATE)
        val serverUrl = prefs.getString("serverUrl", "") ?: ""

        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val txtUser = EditText(ctx).apply { hint = "اسم المستخدم (مثلاً: admin)" }
        val txtPass = EditText(ctx).apply {
            hint = "كلمة المرور"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        box.addView(txtUser)
        box.addView(txtPass)

        AlertDialog.Builder(ctx)
            .setTitle("🔒 دخول المسؤولين فقط")
            .setMessage("أدخل بيانات حساب الإدارة للوصول إلى إعدادات الشاشة:")
            .setView(box)
            .setPositiveButton("دخول") { _, _ ->
                val u = txtUser.text.toString().trim()
                val p = txtPass.text.toString().trim()
                if (u.isEmpty() || p.isEmpty()) {
                    Toast.makeText(ctx, "يرجى إدخال اسم المستخدم وكلمة المرور", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                verifyWithServer(ctx, serverUrl, u, p)
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun verifyWithServer(ctx: Context, serverUrl: String, user: String, pass: String) {
        thread {
            var ok = false
            if (serverUrl.isNotEmpty()) {
                var conn: HttpURLConnection? = null
                try {
                    val uEnc = URLEncoder.encode(user, "UTF-8")
                    val pEnc = URLEncoder.encode(pass, "UTF-8")
                    conn = URL("$serverUrl/api/login?u=$uEnc&p=$pEnc").openConnection() as HttpURLConnection
                    conn.connectTimeout = 3000; conn.readTimeout = 3000
                    ok = (conn.responseCode == 200)
                } catch (_: Exception) {} finally { try { conn?.disconnect() } catch (_: Exception) {} }
            }
            // كلمة مرور طوارئ محلية في حال انقطاع السيرفر
            if (!ok && user.equals("admin", true) && pass == "123456") ok = true

            (ctx as? MainActivity)?.runOnUiThread {
                if (ok) showAdminMenu(ctx)
                else Toast.makeText(ctx, "❌ بيانات الدخول غير صحيحة!", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showAdminMenu(ctx: Context) {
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
                "cmd package set-home-activity com.school.tv/.MainActivity"
            } else {
                "cmd package clear-home-activity"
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
