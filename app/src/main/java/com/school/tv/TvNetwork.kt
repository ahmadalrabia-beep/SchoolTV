package com.school.tv

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.*
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

object TvNetwork {
    fun getDeviceIP(): String {
        try {
            for (intf in NetworkInterface.getNetworkInterfaces()) {
                for (addr in intf.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) return addr.hostAddress ?: ""
                }
            }
        } catch (_: Exception) {}
        return "غير متصل"
    }

    @SuppressLint("HardwareIds")
    fun getDeviceMac(ctx: Context): String {
        try {
            for (intf in NetworkInterface.getNetworkInterfaces()) {
                if (intf.name.equals("wlan0", true) || intf.name.equals("eth0", true)) {
                    val macBytes = intf.hardwareAddress ?: continue
                    val sb = StringBuilder()
                    for (b in macBytes) sb.append(String.format("%02X:", b))
                    if (sb.isNotEmpty()) sb.deleteCharAt(sb.length - 1)
                    val macStr = sb.toString()
                    if (macStr != "02:00:00:00:00:00" && macStr.isNotEmpty()) return macStr
                }
            }
        } catch (_: Exception) {}

        val aid = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "000000000000"
        val clean = aid.uppercase().padEnd(12, '0').take(12)
        return clean.chunked(2).joinToString(":")
    }

    fun getRealDeviceName(ctx: Context): String {
        try {
            val globalName = Settings.Global.getString(ctx.contentResolver, Settings.Global.DEVICE_NAME)
            if (!globalName.isNullOrBlank() && globalName != "Android TV") return globalName.trim()
        } catch (_: Exception) {}
        val model = Build.MODEL ?: "SmartTV"
        val brand = Build.MANUFACTURER ?: ""
        return if (model.startsWith(brand, true)) model else "$brand $model".trim()
    }

    fun fetchStatus(urlStr: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(urlStr).openConnection() as HttpURLConnection
            conn.connectTimeout = 4000
            conn.readTimeout = 4000
            if (conn.responseCode == 404) return "UNREGISTERED"
            BufferedReader(InputStreamReader(conn.inputStream, "UTF-8")).use { it.readText() }
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }

    fun autoDiscoverServer(ctx: Context, onFound: (String, Int, String) -> Unit) {
        thread {
            val found = AtomicBoolean(false)
            val mac = URLEncoder.encode(getDeviceMac(ctx), "UTF-8")
            val devName = URLEncoder.encode(getRealDeviceName(ctx), "UTF-8")

            // 1. اكتشاف فوري عبر UDP Broadcast
            thread {
                try {
                    val sock = DatagramSocket().apply { broadcast = true; soTimeout = 1500 }
                    val msg = "FIND_SCHOOL_SERVER".toByteArray()
                    sock.send(DatagramPacket(msg, msg.size, InetAddress.getByName("255.255.255.255"), 8895))
                    val buf = ByteArray(128)
                    val pkt = DatagramPacket(buf, buf.size)
                    sock.receive(pkt)
                    val reply = String(pkt.data, 0, pkt.length)
                    if (reply.startsWith("SCHOOL_SERVER_HERE|")) {
                        val srvIp = reply.substringAfter("|").trim()
                        val res = fetchStatus("http://$srvIp:8090/hello?mac=$mac&name=$devName")
                        if (res.startsWith("SCHOOL_SERVER_OK|") && found.compareAndSet(false, true)) {
                            val parts = res.split("|")
                            onFound("http://$srvIp:8090", parts[1].toInt(), parts[2])
                        }
                    }
                    sock.close()
                } catch (_: Exception) {}
            }

            // 2. مسح احتياطي للشبكة
            val myIp = getDeviceIP()
            if (!myIp.contains(".")) return@thread
            val prefix = myIp.substringBeforeLast(".") + "."
            val pool = Executors.newFixedThreadPool(30)
            for (i in 1..254) {
                val ip = prefix + i
                if (ip == myIp) continue
                pool.execute {
                    if (found.get()) return@execute
                    try {
                        val res = fetchStatus("http://$ip:8090/hello?mac=$mac&name=$devName")
                        if (res.startsWith("SCHOOL_SERVER_OK|") && found.compareAndSet(false, true)) {
                            val parts = res.split("|")
                            onFound("http://$ip:8090", parts[1].toInt(), parts[2])
                        }
                    } catch (_: Exception) {}
                }
            }
            pool.shutdown()
        }
    }

    fun startBindListener(onBind: (String, Int, String) -> Unit, onUnbind: () -> Unit) {
        thread {
            try {
                val server = ServerSocket(8890)
                while (true) {
                    val client = server.accept()
                    val line = BufferedReader(InputStreamReader(client.getInputStream(), "UTF-8")).readLine() ?: ""
                    client.close()
                    if (line.startsWith("BIND|")) {
                        val p = line.split("|")
                        if (p.size >= 4) onBind("http://${p[1]}:8090", p[2].toInt(), p[3])
                    } else if (line.startsWith("UNBIND")) {
                        onUnbind()
                    }
                }
            } catch (_: Exception) {}
        }
    }
}
