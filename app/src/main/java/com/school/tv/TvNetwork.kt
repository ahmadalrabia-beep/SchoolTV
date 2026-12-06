package com.school.tv

import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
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

    fun autoDiscoverServer(onFound: (String, Int, String) -> Unit) {
        thread {
            val myIp = getDeviceIP()
            if (!myIp.contains(".")) return@thread
            val prefix = myIp.substringBeforeLast(".") + "."
            val pool = Executors.newFixedThreadPool(10)
            val found = AtomicBoolean(false)
            for (i in 1..254) {
                val targetIp = prefix + i
                if (targetIp == myIp) continue
                pool.execute {
                    if (found.get()) return@execute
                    var conn: HttpURLConnection? = null
                    try {
                        conn = URL("http://$targetIp:8090/hello").openConnection() as HttpURLConnection
                        conn.connectTimeout = 1000
                        conn.readTimeout = 1000
                        val res = conn.inputStream.bufferedReader().use { it.readText() }
                        if (res.startsWith("SCHOOL_SERVER_OK|") && found.compareAndSet(false, true)) {
                            val p = res.split("|")
                            val id = p.getOrNull(1)?.toIntOrNull() ?: 1
                            val name = p.getOrNull(2) ?: "شاشة ($id)"
                            onFound("http://$targetIp:8090", id, name)
                        }
                    } catch (_: Exception) {
                    } finally {
                        try { conn?.disconnect() } catch (_: Exception) {}
                    }
                }
            }
            pool.shutdown()
        }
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
                                        var url = p[1].trim()
                                        if (!url.endsWith(":8090")) url = "$url:8090"
                                        onBind(url, p[2].trim().toIntOrNull() ?: 1, if (p.size >= 4) p[3].trim() else "فصل")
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
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(urlStr).openConnection() as HttpURLConnection
            conn.useCaches = false
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            if (conn.responseCode == 404) return "UNREGISTERED"
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }
}
