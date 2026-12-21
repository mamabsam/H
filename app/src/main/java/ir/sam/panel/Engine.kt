package ir.sam.panel

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import java.nio.ByteBuffer
import java.util.Random
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class Frame(val buf: ByteBuffer, val w: Int, val h: Int, val stride: Int) {
    fun red(x: Int, y: Int): Boolean {
        if (x < 0 || y < 0 || x >= w || y >= h) return false
        val i = y * stride + x * 4
        if (i < 0 || i + 2 >= buf.limit()) return false
        val r = buf.get(i).toInt() and 0xFF
        if (r < 120) return false
        val g = buf.get(i + 1).toInt() and 0xFF
        if (r < (g * 1.20f).toInt()) return false
        val b = buf.get(i + 2).toInt() and 0xFF
        return r >= (b * 1.55f).toInt()
    }
    fun lum(x: Int, y: Int): Int {
        if (x < 0 || y < 0 || x >= w || y >= h) return 0
        val i = y * stride + x * 4
        if (i < 0 || i + 2 >= buf.limit()) return 0
        val r = buf.get(i).toInt() and 0xFF
        val g = buf.get(i + 1).toInt() and 0xFF
        val b = buf.get(i + 2).toInt() and 0xFF
        return (r * 77 + g * 151 + b * 28) shr 8
    }
}

class HeadLock(private val ctx: Context, private val cfg: Cfg) {
    private enum class S { IDLE, SEEK, LOCK }
    private val rnd = Random()
    private var st = S.IDLE
    private var streak = 0
    private var vote = 0
    private var duty = 0
    private var climbed = 0f
    private var lastFire = -COOLDOWN
    private var nextAllowed = 0L
    private var lockAt = 0L
    private var lastPulse = 0L
    private var lastRed = false
    private var misses = 0
    var onStatus: ((String) -> Unit)? = null
    private val density get() = ctx.resources.displayMetrics.density
    private fun pxPerDp() = cfg.pxPerDp.takeIf { it in 0.4f..14f } ?: density
    private fun baseDp() = when (cfg.weapon) {
        1 -> 9f; 2 -> 16f; 3 -> 7f; 4 -> 10f; else -> 12f
    }
    private fun off(): Float {
        val jitter = 0.80f + rnd.nextFloat() * 0.40f
        return (baseDp() * pxPerDp() * (if (cfg.smooth) 0.88f else 1f) * jitter).coerceIn(5f, 140f)
    }
    private fun dur(ms: Long) = if (cfg.smooth) (ms * 1.55f).toLong() else ms
    private fun aim(): Pair<Float, Float> {
        val dm = ctx.resources.displayMetrics
        return Pair(dm.widthPixels * 0.80f, dm.heightPixels * 0.56f)
    }
    private fun baseline(): Int {
        val r = cfg.dotSize.toFloat() / SamPanelService.SCALE
        return max(4, (3.1416f * r * r).toInt())
    }
    fun reset() { st = S.IDLE; streak = 0; vote = 0; climbed = 0f; misses = 0; nextAllowed = 0L }
    fun onFrame(f: Frame, now: Long) {
        if (!cfg.hs) { st = S.IDLE; return }
        if (!AimAssistService.ready) return
        val cx = f.w / 2
        val cy = (f.h * 0.50f).toInt()
        val rx = max(4, (f.w * 0.085f).toInt())
        val ry = max(4, (f.h * 0.075f).toInt())
        val minHits = (baseline() * 1.25f).toInt()
        val pass1 = area(f, cx, cy, rx, ry) >= minHits && column(f, cx, cy, ry)
        val pass2 = area(f, cx + 1, cy + 1, rx, ry) >= minHits && column(f, cx + 1, cy + 1, ry)
        val red = pass1 && pass2
        val wasRed = lastRed
        lastRed = red
        if (red) { streak += 2; vote = min(3, vote + 1) } else { streak = 0; vote = max(0, vote - 1) }
        if (now - lastFire < COOLDOWN) return
        if (st == S.IDLE && !wasRed && red && streak >= 3 && vote >= 2) {
            if (now < nextAllowed) return
            if (wantsHead()) {
                nextAllowed = now + 100L + rnd.nextInt(100)
                seek(now)
            } else chest(now)
            return
        }
        when (st) {
            S.SEEK -> if (red) step(now) else settle(now)
            S.LOCK -> {
                if (now - lockAt > HOLD) { st = S.IDLE; return }
                if (red) { lastPulse = now; misses = 0 } else misses++
                if (misses >= 2 && now - lastPulse > RELEASE) { st = S.IDLE; return }
                if (red && now - lastPulse > gap()) pulse(now)
            }
            S.IDLE -> Unit
        }
    }
    private fun column(f: Frame, cx: Int, cy: Int, ry: Int): Boolean {
        var up = 0; var down = 0
        val span = (ry * 2.2f).toInt()
        var d = 2
        while (d <= span) {
            if (f.red(cx, cy - d)) up++
            if (f.red(cx, cy + d)) down++
            d++
        }
        return up >= 2 && down >= 2
    }
    private fun area(f: Frame, cx: Int, cy: Int, rx: Int, ry: Int): Int {
        var h = 0
        var y = cy - ry
        while (y <= cy + ry) {
            var x = cx - rx
            while (x <= cx + rx) { if (f.red(x, y)) h++; x++ }
            y++
        }
        return h
    }
    private fun wantsHead(): Boolean {
        val r = cfg.wasted
        if (r <= 0) return false
        if (r >= 100) return true
        duty = (duty + 1) % 100
        return duty < r
    }
    private fun gap(): Long = if (cfg.tapFire) (TAP + rnd.nextInt(40)) else PULSE
    private fun armDelay(now: Long) { nextAllowed = now + 150L + rnd.nextInt(250) }
    private fun chest(now: Long) {
        val (ax, ay) = aim()
        AimAssistService.swipe(ax, ay, 0f, -off() * 0.5f, dur(50))
        lastFire = now; st = S.LOCK; lockAt = now; lastPulse = now
        armDelay(now); onStatus?.invoke("C2H")
    }
    private fun seek(now: Long) {
        st = S.SEEK; climbed = 0f; misses = 0; lastFire = now
        armDelay(now); onStatus?.invoke("SEEK")
        if (cfg.learned > 3f) {
            val j = (cfg.learned * 0.72f).coerceAtMost(off() * 1.5f)
            val (ax, ay) = aim()
            AimAssistService.swipe(ax, ay, 0f, -j, dur(44))
            climbed = j
        }
    }
    private fun step(now: Long) {
        val o = off()
        val inc = (o * 0.16f).coerceAtLeast(2.0f)
        if (climbed >= o * 1.5f) { lock(now); return }
        val (ax, ay) = aim()
        AimAssistService.swipe(ax, ay, 0f, -inc, dur(28))
        climbed += inc; lastFire = now
    }
    private fun settle(now: Long) {
        val back = climbed * 0.24f
        val (ax, ay) = aim()
        if (back > 1.2f) AimAssistService.swipe(ax, ay, 0f, back, dur(32))
        climbed -= back
        lock(now)
    }
    private fun lock(now: Long) {
        st = S.LOCK; lockAt = now; lastPulse = now; lastFire = now; misses = 0
        if (climbed in 3f..240f) {
            val old = cfg.learned
            cfg.learned = if (old <= 0f) climbed else old * 0.55f + climbed * 0.45f
        }
        if (cfg.crouch && rnd.nextInt(100) < 70) {
            val dm = ctx.resources.displayMetrics
            AimAssistService.tap(dm.widthPixels * 0.72f, dm.heightPixels * 0.86f, 36)
        }
        onStatus?.invoke("LOCK")
    }
    private fun pulse(now: Long) {
        val (ax, ay) = aim()
        val noise = rnd.nextFloat() - 0.5f
        AimAssistService.swipe(ax, ay, 0f, -off() * 0.08f + noise, dur(24))
        lastPulse = now; lastFire = now
    }
    companion object {
        private const val COOLDOWN = 85L
        private const val PULSE = 128L
        private const val TAP = 250L
        private const val RELEASE = 360L
        private const val HOLD = 2200L
    }
}

data class Blip(val x: Float, val y: Float, val w: Float, val h: Float, val weight: Int)

class EspEngine {
    private var stamp = IntArray(0)
    private var gen = 0
    private val stack = IntArray(4096)
    private var minH = 6
    private var step = 2
    private var pa: List<Blip> = emptyList()
    private var pb: List<Blip> = emptyList()
    fun configure(range: Int, w: Int) {
        step = if (w > 900) 3 else 2
        minH = when (range) {
            0 -> (w * 0.070f).toInt().coerceAtLeast(9)
            2 -> (w * 0.018f).toInt().coerceAtLeast(6)
            else -> (w * 0.035f).toInt().coerceAtLeast(7)
        }
    }
    fun reset() { pa = emptyList(); pb = emptyList() }
    fun scan(f: Frame, scale: Float): List<Blip> {
        val raw = detect(f, scale)
        val ok = ArrayList<Blip>(4)
        for (b in raw) if (near(b, pa) && near(b, pb)) ok.add(b)
        pb = pa; pa = raw
        val out = ArrayList<Blip>(ok.size)
        for (b in ok) {
            var dup = false
            for (o in out) {
                if (abs(o.x - b.x) < 20f && abs(o.y - b.y) < 20f) { dup = true; break }
            }
            if (!dup) out.add(b)
        }
        return out
    }
    private fun near(b: Blip, l: List<Blip>): Boolean {
        for (o in l) if (abs(o.x - b.x) < b.w.coerceAtLeast(24f) && abs(o.y - b.y) < b.h.coerceAtLeast(24f)) return true
        return false
    }
    private fun detect(f: Frame, scale: Float): List<Blip> {
        val n = f.w * f.h
        if (stamp.size != n) { stamp = IntArray(n); gen = 0 }
        gen++
        val out = ArrayList<Blip>(8)
        val cx = f.w / 2
        val cy = (f.h * 0.5f).toInt()
        val gx = (f.w * 0.075f).toInt()
        val gy = (f.h * 0.065f).toInt()
        var y = 0
        while (y < f.h) {
            var x = 0
            while (x < f.w) {
                val i = y * f.w + x
                if (stamp[i] != gen && f.red(x, y)) {
                    val r = grow(f, x, y, i)
                    if (r != null) {
                        val bw = r[2] - r[0] + 1
                        val bh = r[3] - r[1] + 1
                        val a = r[4]
                        val tall = bh.toFloat() / bw.toFloat()
                        val onCross = abs((r[0] + r[2]) / 2 - cx) < gx && abs((r[1] + r[3]) / 2 - cy) < gy
                        val solid = a.toFloat() / (bw * bh).toFloat()
                        val tag = bh <= 9 && bw <= 26 && solid > 0.34f
                        val bigEnough = bw >= 3 && bh >= minH
                        val shapeOk = tall in 1.3f..5.0f
                        if (a >= 10 && !onCross && bigEnough && (tag || (shapeOk && solid > 0.28f)) &&
                            bw <= f.w * 0.35f && (tag || run(f, r[0], r[1], r[2], r[3]))
                        ) out.add(Blip((r[0] + r[2]) * 0.5f * scale, (r[1] + r[3]) * 0.5f * scale,
                            bw * scale, bh * scale, a))
                    }
                }
                x += step
            }
            y += step
        }
        if (out.size <= 8) return out
        out.sortByDescending { it.weight }
        return out.subList(0, 8)
    }
    private fun run(f: Frame, minX: Int, minY: Int, maxX: Int, maxY: Int): Boolean {
        val col = (minX + maxX) / 2
        val h = maxY - minY + 1
        if (h < 4) return true
        var red = 0
        var y = minY
        while (y <= maxY) { if (f.red(col, y)) red++; y++ }
        return red >= (h * 0.55f).toInt()
    }
    private fun grow(f: Frame, sx: Int, sy: Int, si: Int): IntArray? {
        var sp = 0
        stack[sp++] = si
        stamp[si] = gen
        var minX = sx; var maxX = sx; var minY = sy; var maxY = sy
        var a = 0
        while (sp > 0) {
            val cur = stack[--sp]
            val px = cur % f.w
            val py = cur / f.w
            a++
            if (px < minX) minX = px
            if (px > maxX) maxX = px
            if (py < minY) minY = py
            if (py > maxY) maxY = py
            if (a > 2600 || sp > stack.size - 8) break
            var d = 0
            while (d < 4) {
                val nx = px + if (d == 0) -step else if (d == 1) step else 0
                val ny = py + if (d == 2) -step else if (d == 3) step else 0
                if (nx >= 0 && ny >= 0 && nx < f.w && ny < f.h) {
                    val ni = ny * f.w + nx
                    if (stamp[ni] != gen && f.red(nx, ny)) {
                        stamp[ni] = gen
                        if (sp < stack.size) stack[sp++] = ni
                    }
                }
                d++
            }
        }
        if (a < 5) return null
        return intArrayOf(minX, minY, maxX, maxY, a)
    }
}

class MacroEngine(private val ctx: Context, private val cfg: Cfg) {
    private val ui = Handler(Looper.getMainLooper())
    private val rnd = Random()
    private var fz: Runnable? = null
    private var gh: Runnable? = null
    private val dm: DisplayMetrics get() = ctx.resources.displayMetrics
    private fun dp(v: Float) = (v * dm.density).toInt().toFloat()
    private fun jit(v: Float) = v + (rnd.nextFloat() * 0.2f - 0.1f) * v
    private fun human() = 50L + rnd.nextInt(101)
    private fun sx() = jit(dm.widthPixels * 0.14f)
    private fun sy() = jit(dm.heightPixels * 0.80f)
    private fun jx() = jit(dm.widthPixels * 0.87f)
    private fun jy() = jit(dm.heightPixels * 0.77f)
    private fun cx() = jit(dm.widthPixels * 0.72f)
    private fun cy() = jit(dm.heightPixels * 0.86f)
    fun fly(done: (() -> Unit)? = null) {
        if (!AimAssistService.ready) { done?.invoke(); return }
        val steps = min(60, (cfg.jumpDist.coerceIn(50, 250) / 4).coerceAtLeast(8))
        var t = human()
        ui.postDelayed({ AimAssistService.tap(jx(), jy(), 40) }, t)
        for (i in 0 until steps) {
            t += 42L + 5 + rnd.nextInt(11)
            ui.postDelayed({ AimAssistService.swipe(sx(), sy(), 0f, -dp(34f), 34) }, t)
        }
        ui.postDelayed({
            AimAssistService.tap(jx(), jy(), 45)
            AimAssistService.swipe(sx(), sy(), 0f, -dp(150f), 120)
        }, t + 30L)
        ui.postDelayed({ done?.invoke() }, t + 240L)
    }
    fun ghostOnce() {
        if (!AimAssistService.ready) return
        AimAssistService.hold(sx(), sy(), 120)
        AimAssistService.tap(cx(), cy(), 40)
        ui.postDelayed({ AimAssistService.tap(jx(), jy(), 40) }, (90 + rnd.nextInt(11)).toLong())
        ui.postDelayed({ AimAssistService.tap(cx(), cy(), 40) }, (180 + rnd.nextInt(11)).toLong())
    }
    fun setGhost(on: Boolean) {
        gh?.let { ui.removeCallbacks(it) }; gh = null
        if (!on) return
        val r = object : Runnable { override fun run() { ghostOnce(); ui.postDelayed(this, 3200) } }
        gh = r; ui.postDelayed(r, 400)
    }
    fun setFreeze(on: Boolean) {
        fz?.let { ui.removeCallbacks(it) }; fz = null
        if (!on) return
        val r = object : Runnable {
            override fun run() {
                AimAssistService.hold(sx(), sy(), 2500)
                ui.postDelayed(this, 2400)
            }
        }
        fz = r; ui.postDelayed(r, 120)
    }
    fun stopAll() { setFreeze(false); setGhost(false) }
}

class FlyEngine(private val ctx: Context, private val cfg: Cfg) {
    private val rnd = Random()
    private val dm: DisplayMetrics get() = ctx.resources.displayMetrics
    private var running = false
    private var lastTarget = 0L
    fun startNormal() {
        if (!AimAssistService.ready) return
        running = true
        val cx = dm.widthPixels * 0.5f
        val cy = dm.heightPixels * 0.5f
        AimAssistService.hold(cx, cy, 60000)
    }
    fun stopNormal() { running = false }
    fun startCar(esp: EspEngine, f: Frame) {
        if (!AimAssistService.ready) return
        if (!cfg.flyCar) return
        val scale = dm.widthPixels.toFloat() / f.w
        val blips = esp.scan(f, scale)
        if (blips.isEmpty()) return
        var best = blips[0]
        var bestD = Float.MAX_VALUE
        val cx = dm.widthPixels * 0.5f
        val cy = dm.heightPixels * 0.5f
        for (b in blips) {
            val d = abs(b.x - cx) + abs(b.y - cy)
            if (d < bestD) { bestD = d; best = b }
        }
        val now = System.currentTimeMillis()
        if (now - lastTarget < 600L) return
        lastTarget = now
        val dx = (best.x - cx) * 0.35f
        val dy = (best.y - cy) * 0.35f
        AimAssistService.swipe(cx, cy, dx, dy, 420)
    }
    fun stopCar() { lastTarget = 0L }
    fun isRunning() = running
}

class HealthRegen(private val ctx: Context, private val cfg: Cfg) {
    private val ui = Handler(Looper.getMainLooper())
    private var lastRegen = 0L
    private val dm: DisplayMetrics get() = ctx.resources.displayMetrics
    fun onShot() {
        if (!cfg.healthOn) return
        val now = System.currentTimeMillis()
        if (now - lastRegen < 300L) return
        lastRegen = now
        val cx = dm.widthPixels * 0.5f
        val cy = dm.heightPixels * 0.5f
        AimAssistService.hold(cx, cy, 120)
        ui.postDelayed({
            AimAssistService.tap(dm.widthPixels * 0.72f, dm.heightPixels * 0.86f, 40)
        }, (80L + (System.currentTimeMillis() % 40)))
    }
    fun stop() { lastRegen = 0L }
}

class SniperLock(private val ctx: Context, private val cfg: Cfg) {
    private val dm: DisplayMetrics get() = ctx.resources.displayMetrics
    private var lastLock = 0L
    fun onFrame(f: Frame, esp: EspEngine) {
        if (!cfg.sniperOn) return
        if (!AimAssistService.ready) return
        val now = System.currentTimeMillis()
        if (now - lastLock < 200L) return
        val sc = dm.widthPixels.toFloat() / f.w
        val blips = esp.scan(f, sc)
        if (blips.isEmpty()) return
        var best = blips[0]
        var bestD = Float.MAX_VALUE
        val cx = dm.widthPixels * 0.5f
        val cy = dm.heightPixels * 0.5f
        for (b in blips) {
            val d = abs(b.x - cx) + abs(b.y - cy)
            if (d < bestD) { bestD = d; best = b }
        }
        lastLock = now
        val dx = (best.x - cx) * 0.4f
        val dy = (best.y - cy) * 0.4f
        if (abs(dx) > 4f || abs(dy) > 4f) AimAssistService.swipe(cx, cy, dx, dy, 180)
    }
    fun reset() { lastLock = 0L }
}

class HavocDouble(private val ctx: Context, private val cfg: Cfg) {
    private val ui = Handler(Looper.getMainLooper())
    private val rnd = Random()
    private val dm: DisplayMetrics get() = ctx.resources.displayMetrics
    private var lastBurst = 0L
    fun fireBurst() {
        if (!cfg.havocOn) return
        if (!AimAssistService.ready) return
        val now = System.currentTimeMillis()
        if (now - lastBurst < 350L) return
        lastBurst = now
        val cx = dm.widthPixels * 0.87f
        val cy = dm.heightPixels * 0.77f
        ui.postDelayed({ AimAssistService.tap(cx, cy, 30) }, (20 + rnd.nextInt(15)).toLong())
        ui.postDelayed({ AimAssistService.tap(cx, cy, 30) }, (130 + rnd.nextInt(30)).toLong())
    }
    fun stop() { lastBurst = 0L }
}

class RecoilComp(private val ctx: Context, private val cfg: Cfg) {
    private val ui = Handler(Looper.getMainLooper())
    private val dm: DisplayMetrics get() = ctx.resources.displayMetrics
    private var lastComp = 0L
    fun maybeComp() {
        if (!cfg.recoilOn) return
        if (!AimAssistService.ready) return
        val now = System.currentTimeMillis()
        if (now - lastComp < 100L) return
        lastComp = now
        val cx = dm.widthPixels * 0.5f
        val cy = dm.heightPixels * 0.5f
        AimAssistService.swipe(cx, cy, 0f, 8f, 60)
    }
    fun stop() { lastComp = 0L }
}
