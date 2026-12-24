package ir.sam.panel

import java.nio.ByteBuffer

class Frame(val buf: ByteBuffer, val w: Int, val h: Int, val stride: Int) {
    fun red(x: Int, y: Int): Boolean {
        if (x < 0 || y < 0 || x >= w || y >= h) return false
        val i = y * stride + x * 4
        if (i < 0 || i + 2 >= buf.limit()) return false
        val r = buf.get(i).toInt() and 0xFF
        if (r < 128) return false
        val g = buf.get(i + 1).toInt() and 0xFF
        if (r < (g * 1.30f).toInt()) return false
        val b = buf.get(i + 2).toInt() and 0xFF
        return r >= (b * 1.50f).toInt()
    }

    fun redCount(cx: Int, cy: Int, radius: Int): Int {
        var c = 0
        var y = cy - radius
        while (y <= cy + radius) {
            var x = cx - radius
            while (x <= cx + radius) {
                if (red(x, y)) c++
                x++
            }
            y++
        }
        return c
    }
}
