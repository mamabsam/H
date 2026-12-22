import ir.sam.panel.Mem
import ir.sam.panel.RootShell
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
            val hit = mem.scan(pid, base, base + 0x3000000, p)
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
        if (speedBase == 0f || speedLast == 0f || abs(cur - speedLast) / speedLast > 0.15f) speedBase = cur
        val jitter = 0.95f + rnd.nextFloat() * 0.10f
        val want = speedBase * mul * jitter
        if (abs(want - cur) < 1f) return false
        speedLast = want
        return mem.write(pid, a, intBytes(Float.floatToIntBits(want)))
    }
    fun hoverStep(posAddr: Long): Boolean {
        if (!ready || posAddr == 0L) return false
        val ya = posAddr + 4
        val y = mem.readFloat(pid, ya)
        if (y < -500f || y > 20000f) return false
        return mem.write(pid, ya, intBytes(Float.floatToIntBits(y + 0.9f)))
    }
    fun freeze(on: Boolean) {
        if (pid <= 0) return
        sh.run(if (on) "kill -STOP $pid" else "kill -CONT $pid", 2000)
    }
    fun detach() {
        freeze(false)
        sh.close()
        pid = 0
        ready = false
        addrs.clear()
        speedBase = 0f
        speedLast = 0f
    }
    private fun intBytes(v: Int) = byteArrayOf(
        (v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte(),
        ((v shr 16) and 0xFF).toByte(), ((v shr 24) and 0xFF).toByte()
    )
}
