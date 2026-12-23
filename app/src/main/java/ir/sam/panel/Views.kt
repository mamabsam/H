package ir.sam.panel

import android.app.ActivityManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class EspView(ctx: Context) : View(ctx) {
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.argb(120, 255, 45, 90)
    }
    private val bone = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(220, 255, 40, 80)
    }
    private val headP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(235, 255, 70, 105)
    }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.argb(200, 255, 90, 120)
    }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 255, 255, 255)
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    @Volatile private var blips: List<Blip> = emptyList()
    private val rect = RectF()

    init {
        isClickable = false
        isFocusable = false
    }

    fun submit(l: List<Blip>) {
        blips = l
        postInvalidateOnAnimation()
    }

    fun clear() {
        if (blips.isEmpty()) return
        blips = emptyList()
        postInvalidateOnAnimation()
    }

    override fun onDraw(c: Canvas) {
        val l = blips
        if (l.isEmpty()) return
        for (b in l) {
            val h = b.h.coerceIn(30f, height * 0.55f)
            val w = b.w.coerceIn(12f, h * 0.45f)
            val top = b.y - h * 0.5f
            val left = b.x - w * 0.5f
            val cx = b.x
            val hr = w * 0.35f
            headP.setAlpha(235)
            c.drawCircle(cx, top + hr, hr, headP)
            c.drawCircle(cx, top + hr, hr * 1.15f, glow)
            val neckY = top + hr * 2f
            val shoulderY = neckY + h * 0.08f
            val chestY = neckY + h * 0.18f
            val waistY = neckY + h * 0.42f
            val hipY = neckY + h * 0.55f
            val kneeY = neckY + h * 0.78f
            val footY = top + h
            line.setAlpha(200)
            c.drawLine(cx, neckY, cx, waistY, line)
            c.drawLine(left, shoulderY, left + w, shoulderY, line)
            c.drawLine(left + w * 0.1f, shoulderY, left + w * 0.1f, chestY, line)
            c.drawLine(left + w * 0.9f, shoulderY, left + w * 0.9f, chestY, line)
            c.drawLine(left + w * 0.1f, chestY, left + w * 0.25f, waistY, line)
            c.drawLine(left + w * 0.9f, chestY, left + w * 0.75f, waistY, line)
            c.drawLine(left + w * 0.2f, waistY, left + w * 0.35f, hipY, line)
            c.drawLine(left + w * 0.8f, waistY, left + w * 0.65f, hipY, line)
            c.drawLine(left + w * 0.35f, hipY, left + w * 0.35f, kneeY, line)
            c.drawLine(left + w * 0.65f, hipY, left + w * 0.65f, kneeY, line)
            c.drawLine(left + w * 0.35f, kneeY, left + w * 0.3f, footY, line)
            c.drawLine(left + w * 0.65f, kneeY, left + w * 0.7f, footY, line)
            rect.set(left + w * 0.25f, chestY - h * 0.05f, left + w * 0.75f, waistY)
            bone.setAlpha(90)
            c.drawRoundRect(rect, w * 0.2f, w * 0.2f, bone)
            txt.textSize = (w * 0.5f).coerceIn(14f, 28f)
            c.drawText("${(h / 12).toInt()}", cx, rect.centerY() + txt.textSize * 0.35f, txt)
        }
    }
}

class CrosshairView(ctx: Context) : View(ctx) {
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        color = Color.argb(210, 255, 59, 107)
    }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(235, 255, 59, 107)
    }
    private var r = 22f

    init {
        isClickable = false
        isFocusable = false
    }

    fun setRadius(v: Float) {
        r = v.coerceIn(12f, 46f)
        postInvalidateOnAnimation()
    }

    override fun onDraw(c: Canvas) {
        val x = width / 2f
        val y = height / 2f
        c.drawCircle(x, y, r, ring)
        c.drawCircle(x, y, 2.6f, core)
        c.drawLine(x - r - 7f, y, x - r + 3f, y, ring)
        c.drawLine(x + r - 3f, y, x + r + 7f, y, ring)
        c.drawLine(x, y - r - 7f, x, y - r + 3f, ring)
        c.drawLine(x, y + r - 3f, x, y + r + 7f, ring)
    }
}

class GemsOverlay(private val ctx: Context) {
    private var root: View? = null
    private var count: TextView? = null

    fun build(): View {
        val pill = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(ctx, 12f), Ui.dp(ctx, 6f), Ui.dp(ctx, 14f), Ui.dp(ctx, 6f))
            background = GradientDrawable().apply {
                cornerRadius = Ui.dp(ctx, 18f).toFloat()
                setColor(Color.parseColor("#E60B0F14"))
                setStroke(Ui.dp(ctx, 1f), Color.parseColor("#66FF3B6B"))
            }
        }
        pill.addView(Ui.label(ctx, "\u25C6", 15f, Ui.PINK))
        val c = Ui.label(ctx, "", 14f, "#FFFFFF", true).apply {
            setPadding(Ui.dp(ctx, 5f), 0, 0, 0)
        }
        pill.addView(c)
        count = c
        root = pill
        return pill
    }

    fun set(v: Int) {
        val s = v.toString()
        val sb = StringBuilder()
        for ((i, ch) in s.withIndex()) {
            if (i > 0 && (s.length - i) % 3 == 0) sb.append(',')
            sb.append(ch)
        }
        count?.text = sb.toString()
    }

    fun view(): View? = root
    fun reset() { root = null; count = null }
}

class VpnBadge(private val ctx: Context, private val net: NetInfo) {
    private val ui = Handler(Looper.getMainLooper())
    private var view: TextView? = null
    private var running = false
    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            update()
            ui.postDelayed(this, 3000L)
        }
    }

    fun start() {
        if (running) return
        running = true
        ui.post(tick)
    }

    fun stop() {
        running = false
        ui.removeCallbacks(tick)
        removeView()
    }

    private fun update() {
        val vpn = net.isVpnActive(ctx)
        val proxy = net.isProxyActive(ctx)
        if (!vpn && !proxy) {
            removeView()
            return
        }
        val text = when {
            vpn && proxy -> "VPN+PROXY"
            vpn -> "VPN"
            else -> "PROXY"
        }
        val color = when {
            vpn && proxy -> "#FF3B6B"
            vpn -> "#00C853"
            else -> "#FFB020"
        }
        val v = view ?: createView()
        v.text = text
        v.setTextColor(Color.parseColor(color))
    }

    private fun createView(): TextView {
        val v = TextView(ctx).apply {
            textSize = 9f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#CC000000"))
            setPadding(Ui.dp(ctx, 6f), Ui.dp(ctx, 2f), Ui.dp(ctx, 6f), Ui.dp(ctx, 2f))
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = Ui.dp(ctx, 8f)
            y = Ui.dp(ctx, 8f)
        }
        try {
            (ctx as? SamPanelService)?.windowManager()?.addView(v, lp)
        } catch (_: Throwable) {}
        view = v
        return v
    }

    private fun removeView() {
        val v = view ?: return
        view = null
        try {
            (ctx as? SamPanelService)?.windowManager()?.removeView(v)
        } catch (_: Throwable) {}
    }
}

class FpsView(private val ctx: Context) {
    private var root: View? = null
    private var txt: TextView? = null

    fun build(): View {
        val v = TextView(ctx).apply {
            text = "0 FPS"
            textSize = 11f
            setTextColor(Color.parseColor("#00C853"))
            setBackgroundColor(Color.parseColor("#CC000000"))
            setPadding(Ui.dp(ctx, 8f), Ui.dp(ctx, 4f), Ui.dp(ctx, 8f), Ui.dp(ctx, 4f))
        }
        txt = v
        root = v
        return v
    }

    fun set(fps: Int) {
        txt?.text = "$fps FPS"
    }

    fun view(): View? = root
    fun reset() { root = null; txt = null }
}

class FpsCounter {
    private var count = 0
    private var lastTime = 0L
    private var fps = 0

    fun onFrame(now: Long) {
        if (lastTime == 0L) {
            lastTime = now
            count = 0
            return
        }
        count++
        if (now - lastTime >= 1000L) {
            fps = count
            count = 0
            lastTime = now
        }
    }

    fun current(): Int = fps
    fun reset() { count = 0; lastTime = 0L; fps = 0 }
}

class FpsBooster(private val ctx: Context) {
    fun boost() {
        try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val pkgs = am.runningAppProcesses ?: return
            for (p in pkgs) {
                if (p.processName != ctx.packageName) {
                    am.killBackgroundProcesses(p.processName)
                }
            }
        } catch (_: Throwable) {}
        try {
            ctx.cacheDir.deleteRecursively()
        } catch (_: Throwable) {}
    }
}
