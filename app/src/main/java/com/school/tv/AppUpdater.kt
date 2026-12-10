package com.school.tv

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

object AppUpdater {
    fun downloadAndInstall(ctx: Context, apkUrl: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(ctx, "⏳ جاري تحميل تحديث تطبيق الشاشة من السيرفر...", Toast.LENGTH_LONG).show()
        }
        thread {
            try {
                val outFile = File(ctx.cacheDir, "schooltv_update.apk")
                if (outFile.exists()) outFile.delete()

                val conn = URL(apkUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 10000; conn.readTimeout = 60000
                conn.inputStream.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                conn.disconnect()

                val apkUri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", outFile)
                } else {
                    Uri.fromFile(outFile)
                }

                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ctx.startActivity(installIntent)
            } catch (e: Exception) {
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(ctx, "⚠ تعذر تحميل التحديث: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
