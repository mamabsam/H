package ir.sam.panel

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.telephony.TelephonyManager
import android.util.Base64
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.NetworkInterface
import java.util.Random
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class RootShell {
    private var proc: Process? = null
    private var out: BufferedReader? = null
    private var inp: BufferedWriter? = null
    fun open(): Boolean {
        close()
        return try {
            val p = ProcessBuilder("su").redirectErrorStream(true).start()
            proc = p
            out = BufferedReader(InputStreamReader(p.inputStream))
            inp = BufferedWriter(OutputStreamWriter(p.outputStream))
            run("id", 2500).contains("uid=0")
        } catch (_: Throwable) { close(); false }
    }
    fun run(cmd: String, t: Long = 6000): String {
        val w = inp ?: return ""
        val r = out ?: return ""
        return try {
            w.write(cmd); w.write("\n"); w.write("echo $M\n"); w.flush()
            val sb = StringBuilder()
            val end = System.currentTimeMillis() + t
            while (System.currentTimeMillis() < end) {
                if (r.ready()) {
                    val line = r.readLine() ?: break
                    if (line.trim() == M) break
                    sb.append(line).append('\n')
                } else Thread.sleep(4)
            }
            sb.toString()
        } catch (_: Throwable) { "" }
    }
    fun close() {
        try { inp?.close() } catch (_: Throwable) {}
        try { out?.close() } catch (_: Throwable) {}
        try { proc?.destroy() } catch (_: Throwable) {}
        inp = null; out = null; proc = null
    }
    companion object { private const val M = "__E__" }
}

class Mem(private val sh: RootShell) {
    fun pidOf(pkg: String): Int =
        sh.run("pidof $pkg", 3000).trim().split(Regex("\\s+")).firstOrNull()?.toIntOrNull() ?: 0
    fun base(pid: Int, mod: String): Long {
        if (pid <= 0) return 0L
        for (l in sh.run("cat /proc/$pid/maps", 6000).lineSequence()) {
            if (l.endsWith(mod)) {
                val p = l.trim().split(Regex("\\s+"))
                if (p.isNotEmpty()) return p[0].split('-')[0].toLongOrNull(16) ?: 0L
            }
        }
        return 0L
    }
    fun read(pid: Int, addr: Long, size: Int): ByteArray {
        if (pid <= 0 || addr <= 0 || size <= 0) return ByteArray(0)
        val head = (addr % B).toInt()
        val b0 = addr - head
        val blocks = ((head + size) + B - 1) / B
        val raw = sh.run("dd if=/proc/$pid/mem bs=$B skip=${b0 / B} count=$blocks 2>/dev/null | base64", 9000)
        val c = raw.filter { !it.isWhitespace() }
        if (c.isEmpty()) return ByteArray(0)
        val bytes = try { Base64.decode(c, Base64.DEFAULT) } catch (_: Throwable) { return ByteArray(0) }
        val f = min(head, bytes.size)
        val t = min(head + size, bytes.size)
        if (f >= t) return ByteArray(0)
        return bytes.copyOfRange(f, t)
    }
    fun write(pid: Int, addr: Long, data: ByteArray): Boolean {
        if (pid <= 0 || addr <= 0 || data.isEmpty()) return false
        val head = (addr % B).toInt()
        val b0 = addr - head
        val need = head + data.size
        val blocks = (need + B - 1) / B
        val ex = read(pid, b0, blocks * B)
        val m = ByteArray(max(ex.size, need))
        System.arraycopy(ex, 0, m, 0, ex.size)
        System.arraycopy(data, 0, m, head, data.size)
        sh.run("echo ${Base64.encodeToString(m, Base64.NO_WRAP)} | base64 -d | " +
            "dd of=/proc/$pid/mem bs=$B seek=${b0 / B} conv=notrunc 2>/dev/null", 9000)
        return true
    }
    fun readInt(pid: Int, a: Long): Int {
        val b = read(pid, a, 4)
        if (b.size < 4) return 0
        return (b[0].toInt() and 0xFF) or ((b[1].toInt() and 0xFF) shl 8) or
            ((b[2].toInt() and 0xFF) shl 16) or ((b[3].toInt() and 0xFF) shl 24)
    }
    fun readFloat(pid: Int, a: Long): Float = Float.fromBits(readInt(pid, a))
    fun scan(pid: Int, from: Long, to: Long, pat: IntArray): Long {
        if (pid <= 0 || from <= 0 || to <= from || pat.isEmpty()) return 0L
        val chunk = 256 * 1024
        var a = from
        var carry = ByteArray(0)
        while (a < to) {
            val size = min(chunk.toLong(), to - a).toInt()
            val buf = read(pid, a, size)
            if (buf.isEmpty()) { a += size; carry = ByteArray(0); continue }
            val j = ByteArray(carry.size + buf.size)
            System.arraycopy(carry, 0, j, 0, carry.size)
            System.arraycopy(buf, 0, j, carry.size, buf.size)
            val idx = match(j, pat)
            if (idx >= 0) return a - carry.size + idx
            carry = if (j.size >= pat.size) j.copyOfRange(j.size - pat.size + 1, j.size) else j
            a += size
        }
        return 0L
    }
    private fun match(h: ByteArray, p: IntArray): Int {
        if (h.size < p.size) return -1
        for (i in 0..(h.size - p.size)) {
            var ok = true
            var k = 0
            while (k < p.size) {
                val w = p[k]
                if (w >= 0 && (h[i + k].toInt() and 0xFF) != w) { ok = false; break }
                k++
            }
            if (ok) return i
        }
        return -1
    }
    companion object { const val B = 4096L }
}

object Signatures {
    data class Sig(val key: String, val pat: String)
    val all = listOf(
        Sig("walk_speed", "00 00 16 44 ?? ?? ?? ?? 00 00 20 42 ?? ?? ?? ?? 00 00 00 00 00 00 80 3F"),
        Sig("local_pos", "00 00 80 3F 00 00 00 00 00 00 00 00 00 00 00 00 ?? ?? ?? ?? 00 00 80 3F"),
        Sig("camera", "00 00 80 3F 00 00 00 00 00 00 00 00 00 00 00 00 ?? ?? ?? ?? ?? ?? ?? ??"),
        Sig("entity_list", "08 00 00 00 ?? ?? ?? ?? 10 00 00 00 ?? ?? ?? ?? 18 00 00 00"),
        Sig("gem_value", "10 27 00 00 00 00 00 00 ?? ?? ?? ?? 00 00 00 00"),
        Sig("coin_value", "40 42 0F 00 00 00 00 00 ?? ?? ?? ?? 00 00 00 00")
    )
    fun parse(p: String): IntArray {
        val o = ArrayList<Int>(p.length / 3)
        for (t in p.trim().split(Regex("\\s+"))) o.add(if (t == "??") -1 else t.toInt(16))
        return o.toIntArray()
    }
}

class RootBridge(private val cfg: Cfg) {
    private val sh = RootShell()
    private val rnd = Random()
    val mem: Mem get() = Mem(sh)
    var pid = 0
        private set
    var ready = false
        private set
    internal val addrs = HashMap<String, Long>()
    private var speedBase = 0f
    private var speedLast = 0f

    fun addr(k: String) = addrs[k] ?: 0L
    fun hasAddrs(): Boolean = addrs.isNotEmpty()
    fun shell(cmd: String, t: Long = 6000): String = sh.run(cmd, t)

    fun attach(pkg: String): Boolean {
        if (!sh.open()) { ready = false; return false }
        pid = mem.pidOf(pkg)
        if (pid <= 0) { ready = false; return false }
        ready = mem.base(pid, "libil2cpp.so") != 0L
        return ready
    }

    fun resolve(): Int {
        if (!ready) return 0
        addrs.clear()
        val base = mem.base(pid, "libil2cpp.so")
        if (base == 0L) return 0
        for (s in Signatures.all) {
            val p = Signatures.parse(s.pat)
            if (p.isEmpty()) continue
            val hit = mem.scan(pid, base, base + 0x3000000L, p)
            if (hit != 0L) addrs[s.key] = hit
        }
        return addrs.size
    }

    fun writeInt(key: String, v: Int): Boolean {
        val a = addrs[key] ?: return false
        if (a == 0L) return false
        return mem.write(pid, a, intBytes(v))
    }

    fun applySpeed(mul: Float): Boolean {
        if (!ready) return false
        val a = addr("walk_speed")
        if (a == 0L) return false
        val cur = mem.readFloat(pid, a)
        if (cur < 80f || cur > 1600f) return false
        val last = speedLast
        if (speedBase == 0f || last == 0f || abs(cur - last) / last > 0.15f) speedBase = cur
        val jitter = 0.95f + rnd.nextFloat() * 0.10f
        val want = speedBase * mul * jitter
        if (abs(want - cur) < 1f) return false
        speedLast = want
        return mem.write(pid, a, intBytes(want.toRawBits()))
    }

    fun hoverStep(posAddr: Long): Boolean {
        if (!ready || posAddr == 0L) return false
        val ya = posAddr + 4L
        val y = mem.readFloat(pid, ya)
        if (y < -500f || y > 20000f) return false
        return mem.write(pid, ya, intBytes((y + 0.9f).toRawBits()))
    }

    fun freeze(on: Boolean) {
        if (pid <= 0) return
        sh.run(if (on) "kill -STOP $pid" else "kill -CONT $pid", 2000)
    }

    fun readGamePrefs(pkg: String, name: String): String =
        sh.run("cat /data/data/$pkg/shared_prefs/$name.xml 2>/dev/null", 4000)

    fun writeGamePrefs(pkg: String, name: String, key: String, value: String): Boolean {
        val path = "/data/data/$pkg/shared_prefs/$name.xml"
        sh.run("test -f $path && sed -i 's|name=\"$key\" value=\"[^\"]*\"|name=\"$key\" value=\"$value\"|g' $path", 4000)
        return (sh.run("grep -c '$key' $path 2>/dev/null", 3000).trim().toIntOrNull() ?: 0) > 0
    }

    fun readGameDatabase(pkg: String, name: String): ByteArray = readB64("/data/data/$pkg/databases/$name")
    fun writeGameDatabase(pkg: String, name: String, data: ByteArray): Boolean =
        writeB64("/data/data/$pkg/databases/$name", data)
    fun listGameFiles(pkg: String, path: String): List<String> =
        sh.run("ls /data/data/$pkg/$path 2>/dev/null", 4000)
            .lineSequence().filter { it.isNotBlank() }.toList()
    fun readGameFile(pkg: String, path: String): ByteArray = readB64("/data/data/$pkg/$path")
    fun writeGameFile(pkg: String, path: String, data: ByteArray): Boolean =
        writeB64("/data/data/$pkg/$path", data)

    private fun readB64(path: String): ByteArray {
        val raw = sh.run("cat $path 2>/dev/null | base64", 8000).filter { !it.isWhitespace() }
        if (raw.isEmpty()) return ByteArray(0)
        return try { Base64.decode(raw, Base64.DEFAULT) } catch (_: Throwable) { ByteArray(0) }
    }
    private fun writeB64(path: String, data: ByteArray): Boolean {
        if (data.isEmpty()) return false
        sh.run("echo ${Base64.encodeToString(data, Base64.NO_WRAP)} | base64 -d > $path", 8000)
        return true
    }
    private fun intBytes(v: Int) = byteArrayOf(
        (v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte(),
        ((v shr 16) and 0xFF).toByte(), ((v shr 24) and 0xFF).toByte()
    )

    fun detach() {
        freeze(false)
        sh.close()
        pid = 0
        ready = false
        addrs.clear()
        speedBase = 0f
        speedLast = 0f
    }
}

class NetInfo {
    fun getConnectionType(ctx: Context): String {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val n = cm.activeNetwork ?: return "none"
            val c = cm.getNetworkCapabilities(n) ?: return "none"
            when {
                c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
                c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile"
                c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
                c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
                else -> "other"
            }
        } catch (_: Throwable) { "unknown" }
    }
    fun getCarrierName(ctx: Context): String {
        return try {
            val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            tm.networkOperatorName.ifBlank { "unknown" }
        } catch (_: Throwable) { "unknown" }
    }
    fun getCarrierCountry(ctx: Context): String {
        return try {
            val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            tm.networkCountryIso.ifBlank { "unknown" }
        } catch (_: Throwable) { "unknown" }
    }
    fun getWifiInfo(ctx: Context): String {
        return try {
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val i = wm.connectionInfo
            if (i == null || i.ssid == null) "off" else "${i.ssid} ${i.linkSpeed}Mbps"
        } catch (_: Throwable) { "unknown" }
    }
    fun getMobileInfo(ctx: Context): String {
        return try {
            val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            "${tm.networkType} ${getCarrierName(ctx)}"
        } catch (_: Throwable) { "unknown" }
    }
    fun getIpAddress(): String {
        return try {
            for (n in NetworkInterface.getNetworkInterfaces()) {
                if (!n.isUp || n.isLoopback) continue
                for (a in n.inetAddresses) {
                    val h = a.hostAddress ?: continue
                    if (!h.contains(':')) return h
                }
            }
            "unknown"
        } catch (_: Throwable) { "unknown" }
    }
    fun isVpnActive(ctx: Context): Boolean {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val n = cm.activeNetwork ?: return false
            val c = cm.getNetworkCapabilities(n) ?: return false
            c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        } catch (_: Throwable) { false }
    }
    fun isProxyActive(ctx: Context): Boolean = isVpnActive(ctx)
}
