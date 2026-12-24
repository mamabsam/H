package ir.sam.panel

import kotlin.math.abs

data class Blip(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val weight: Int
)

class EspEngine {
    private var stamp = IntArray(0)
    private var gen = 0
    private val stack = IntArray(4096)
    private var minH = 6
    private var step = 2

    fun configure(range: Int, w: Int) {
        step = if (w > 900) 3 else 2
        minH = when (range) {
            0 -> (w * 0.070f).toInt().coerceAtLeast(9)
            2 -> (w * 0.018f).toInt().coerceAtLeast(6)
            else -> (w * 0.035f).toInt().coerceAtLeast(7)
        }
    }

    fun scan(f: Frame, scale: Float): List<Blip> {
        val n = f.w * f.h
        if (stamp.size != n) {
            stamp = IntArray(n)
            gen = 0
        }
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
                        val onCross = abs((r[0] + r[2]) / 2 - cx) < gx &&
                            abs((r[1] + r[3]) / 2 - cy) < gy
                        val solid = a.toFloat() / (bw * bh).toFloat()
                        val tag = bh <= 9 && bw <= 26 && solid > 0.34f
                        val bigEnough = bw >= 3 && bh >= minH
                        val shapeOk = tall in 1.3f..5.0f
                        if (a >= 10 && !onCross && bigEnough &&
                            (tag || (shapeOk && solid > 0.28f)) &&
                            bw <= f.w * 0.35f
                        ) {
                            out.add(
                                Blip(
                                    (r[0] + r[2]) * 0.5f * scale,
                                    (r[1] + r[3]) * 0.5f * scale,
                                    bw * scale,
                                    bh * scale,
                                    a
                                )
                            )
                        }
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

    private fun grow(f: Frame, sx: Int, sy: Int, si: Int): IntArray? {
        var sp = 0
        stack[sp++] = si
        stamp[si] = gen
        var minX = sx
        var maxX = sx
        var minY = sy
        var maxY = sy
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
