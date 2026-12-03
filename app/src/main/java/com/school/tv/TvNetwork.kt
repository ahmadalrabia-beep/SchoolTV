package com.school.tv

import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URL
import kotlin.concurrent.thread

object TvNetwork {
    fun getDeviceIP(): String {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            for (intf in interfaces) {
                for (addr in intf.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) return addr.hostAddress ?: ""
                }
            }
        } catch (_: Exception) {}
        return "غير متصل بالشبكة"
    }

    fun startBindListener(onBind: (String, Int, String) -> Unit, onUnbind: () -> Unit) {
        thread {
            while (true) {
                try {
                    val serverSocket = ServerSocket()
                    serverSocket.reuseAddress = true
                    serverSocket.bind(InetSocketAddress(8890))
                    while (true) {
                        val client = serverSocket.accept()
                        thread {
                            try {
                                val line = client.getInputStream().bufferedReader().readLine() ?: ""
                                val writer = client.getOutputStream().bufferedWriter()
                                if (line.startsWith("DISCOVER")) {
                                    writer.write("SCHOOLTV_READY\n"); writer.flush()
                                } else if (line.startsWith("BIND|")) {
                                    val p = line.split("|")
                                    if (p.size >= 3) {
                                        onBind(p[1].trim(), p[2].trim().toIntOrNull() ?: 1, if (p.size >= 4) p[3].trim() else "فصل")
                                        writer.write("BOUND_OK\n"); writer.flush()
                                    }
                                } else if (line.startsWith("UNBIND")) {
                                    onUnbind()
                                    writer.write("UNBOUND_OK\n"); writer.flush()
                                }
                                client.close()
                            } catch (_: Exception) {}
                        }
                    }
                } catch (_: Exception) {
                    Thread.sleep(3000)
                }
            }
        }
    }

    fun fetchStatus(urlStr: String): String {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.connectTimeout = 2500
        conn.readTimeout = 2500
        if (conn.responseCode == 404) return "UNREGISTERED"
        return conn.inputStream.bufferedReader().readText()
    }
}
