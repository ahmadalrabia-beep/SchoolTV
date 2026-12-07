package com.school.tv

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object MediaCache {
    fun getLocalOrDownload(ctx: Context, remoteUrl: String): String {
        if (!remoteUrl.startsWith("http")) return remoteUrl
        return try {
            val fileName = remoteUrl.substringAfterLast("/").replace(Regex("[^a-zA-Z0-9._-]"), "_")
            if (fileName.isEmpty()) return remoteUrl
            val cacheDir = File(ctx.cacheDir, "school_media").apply { mkdirs() }
            val localFile = File(cacheDir, fileName)
            if (localFile.exists() && localFile.length() > 1024) {
                return localFile.absolutePath
            }
            val conn = URL(remoteUrl).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 20000
            if (conn.responseCode == 200) {
                conn.inputStream.use { input ->
                    FileOutputStream(localFile).use { output -> input.copyTo(output) }
                }
                cleanOldCache(cacheDir)
                return localFile.absolutePath
            }
            remoteUrl
        } catch (_: Exception) {
            remoteUrl
        }
    }

    private fun cleanOldCache(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        if (files.size > 25) {
            files.drop(25).forEach { try { it.delete() } catch (_: Exception) {} }
        }
    }
}
