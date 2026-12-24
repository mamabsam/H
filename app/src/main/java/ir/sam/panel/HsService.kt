package ir.sam.panel

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlin.math.abs
import kotlin.math.max

class HsService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var cfg: Cfg
    private var proj: MediaProjection? = null
    private var reader: ImageReader? = null
    private var vd: VirtualDisplay? = null
    private var th: HandlerThread? = null
    private var wk: Handler? = null
    private val ui = Handler(Looper.getMainLooper())

    private lateinit var esp: EspEngine
    private lateinit var espView: EspView

    private var panelView: View? = null
    private var fpsView: TextView? = null
    private var menuBtn: TextView? = null
    private var dockViews: MutableList<TextView> = mutableListOf()
    private var lastFire = 0L
    private var lastCrouch = 0L
    private var fpsCount = 0
    private var fpsLast = 0L
    private var lastFrame = 0L
    private var busy = false

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        cfg = Cfg(this)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        esp = EspEngine()
        espView = EspView(this)
        th = HandlerThread("hs", android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY)
            .also { it.start() }
        wk = Handler(th!!.looper)
    }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        startForeground(1001, buildNotification())
        val code = i?.getIntExtra("code", 0) ?: 0
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33)
            i?.getParcelableExtra("data", Intent::class.java)
        else @Suppress("DEPRECATION") i?.getParcelableExtra("data")
        if (reader == null && code != 0 && data != null) capture(code, data)
        if (dockViews.isEmpty()) buildDock()
        if (menuBtn == null) buildMenuButton()
        refreshEspView()
        refreshFps()
        refreshDock()
        return START_STICKY
    }

    private fun capture(code: Int, data: Intent) {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val p = try { mgr.getMediaProjection(code, data) } catch (_: Throwable) { null } ?: return
        proj = p
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { release() }
        }, wk)
        val dm = resources.displayMetrics
        val w = max(128, dm.widthPixels / 6)
        val h = max(128, dm.heightPixels / 6)
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3)
        reader = r
        vd = try {
            p.createVirtualDisplay(
                "hs", w, h, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                r.surface, null, wk
            )
        } catch (_: Throwable) { null }
        r.setOnImageAvailableListener({ ir ->
            val img = try { ir.acquireLatestImage() } catch (_: Throwable) { null }
                ?: return@setOnImageAvailableListener
            try {
                if (!busy) frame(img)
            } catch (_: Throwable) {
            } finally {
                img.close()
            }
        }, wk)
    }

    private fun frame(img: Image) {
        val now = System.currentTimeMillis()
        val ts = img.timestamp / 1_000_000L
        if (abs(now - ts) > 300) return

        if (fpsLast == 0L) {
            fpsLast = now
            fpsCount = 0
        }
        fpsCount++
        if (now - fpsLast >= 1000) {
            val cur = fpsCount
            fpsCount = 0
            fpsLast = now
            ui.post { fpsView?.text = "$cur FPS" }
        }

        val pl = img.planes[0]
        val f = Frame(pl.buffer, img.width, img.height, pl.rowStride)
        val dm = resources.displayMetrics
        val scale = dm.widthPixels.toFloat() / f.w

        if (cfg.esp) {
            val blips = esp.scan(f, scale)
            ui.post { espView.submit(blips) }
        } else {
            ui.post { espView.clear() }
        }

        if (cfg.hs && TouchService.ready && now - lastFrame > 60) {
            lastFrame = now
            headshot(f, now, dm, scale)
        }

        if (cfg.crouch && TouchService.ready && now - lastCrouch > 1500) {
            lastCrouch = now
            TouchService.tap(dm.widthPixels * 0.72f, dm.heightPixels * 0.86f, 30)
        }
    }

    private fun headshot(f: Frame, now: Long, dm: android.util.DisplayMetrics, scale: Float) {
        val cx = f.w / 2
        val cy = (f.h * 0.50f).toInt()
        val rx = max(4, (f.w * 0.085f).toInt())
        val ry = max(4, (f.h * 0.075f).toInt())
        var bestX = -1
        var bestY = -1
        var bestScore = 0
        var y = cy - ry
        while (y <= cy + ry) {
            var x = cx - rx
            while (x <= cx + rx) {
                if (f.red(x, y)) {
                    val s = f.redCount(x, y, 4)
                    if (s > bestScore) {
                        bestScore = s
                        bestX = x
                        bestY = y
                    }
                }
                x++
            }
            y++
        }
        if (bestScore < 6) return
        val dx = (bestX - cx) * 0.35f * scale
        val dy = (bestY - cy) * 0.35f * scale
        if (abs(dx) < 2f && abs(dy) < 2f) return
        val amp = if (cfg.smooth) 0.7f else 1.0f
        TouchService.swipe(
            dm.widthPixels * 0.5f,
            dm.heightPixels * 0.5f,
            dx * amp,
            dy * amp,
            if (cfg.smooth) 65L else 40L
        )
        lastFire = now
    }

    private fun buildDock() {
        val keys = listOf("freeze", "ghost", "fly", "fly_car")
        val glyphs = mapOf(
            "freeze" to "F",
            "ghost" to "G",
            "fly" to "J",
            "fly_car" to "C"
        )
        val colors = mapOf(
            "freeze" to "#3A6BFF",
            "ghost" to "#FF3B6B",
            "fly" to "#8B00FF",
            "fly_car" to "#00C853"
        )
        val dm = resources.displayMetrics
        val size = (dm.widthPixels * 0.13f).toInt().coerceIn(56, 88)
        val gap = 12
        val baseY = (dm.heightPixels * 0.42f).toInt()

        for ((i, key) in keys.withIndex()) {
            val tv = TextView(this).apply {
                text = glyphs[key]
                textSize = 16f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setBackgroundDrawable(Ui.round(this@HsService, 16f, colors[key]!!))
                tag = key
                setOnClickListener { toggleDock(key) }
            }
            val lp = WindowManager.LayoutParams(
                size, size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = Ui.dp(this@HsService, 12f)
                y = baseY + i * (size + gap)
            }
            try {
                wm.addView(tv, lp)
                dockViews.add(tv)
            } catch (_: Throwable) {}
        }
    }

    private fun toggleDock(key: String) {
        when (key) {
            "freeze" -> cfg.freeze = !cfg.freeze
            "ghost" -> cfg.ghost = !cfg.ghost
            "fly" -> cfg.flyNormal = !cfg.flyNormal
            "fly_car" -> cfg.flyCar = !cfg.flyCar
        }
        refreshDock()
    }

    private fun refreshDock() {
        for (v in dockViews) {
            val key = v.tag as? String ?: continue
            val on = when (key) {
                "freeze" -> cfg.freeze
                "ghost" -> cfg.ghost
                "fly" -> cfg.flyNormal
                "fly_car" -> cfg.flyCar
                else -> false
            }
            v.alpha = if (on) 1f else 0.5f
        }
    }

    private fun buildMenuButton() {
        val tv = TextView(this).apply {
            text = "≡"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundDrawable(Ui.round(this@HsService, 14f, Ui.CARD, Ui.LINE))
            setOnClickListener { showPanel() }
        }
        val size = Ui.dp(this, 44f)
        val lp = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = Ui.dp(this@HsService, 12f)
            y = Ui.dp(this@HsService, 80f)
        }
        try {
            wm.addView(tv, lp)
            menuBtn = tv
        } catch (_: Throwable) {}
    }

    private fun showPanel() {
        if (panelView != null) {
            hidePanel()
            return
        }
        val panel = Panel(this, cfg, actions)
        val v = panel.build()
        val lp = WindowManager.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.85f).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = Ui.dp(this@HsService, 80f)
        }
        try {
            wm.addView(v, lp)
            panelView = v
        } catch (_: Throwable) {}
    }

    private fun hidePanel() {
        if (panelView != null) {
            try { wm.removeView(panelView) } catch (_: Throwable) {}
            panelView = null
        }
    }

    private fun refreshEspView() {
        if (cfg.esp) {
            if (espView.parent == null) {
                try {
                    wm.addView(
                        espView,
                        WindowManager.LayoutParams(
                            WindowManager.LayoutParams.MATCH_PARENT,
                            WindowManager.LayoutParams.MATCH_PARENT,
                            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                            PixelFormat.TRANSLUCENT
                        )
                    )
                } catch (_: Throwable) {}
            }
        } else {
            if (espView.parent != null) {
                try { wm.removeView(espView) } catch (_: Throwable) {}
            }
            espView.clear()
        }
    }

    private fun refreshFps() {
        val ex = fpsView
        if (!cfg.fpsCounter) {
            if (ex != null) try { wm.removeView(ex) } catch (_: Throwable) {}
            fpsView = null
            return
        }
        if (ex == null) {
            val v = TextView(this).apply {
                text = "0 FPS"
                textSize = 11f
                setTextColor(Color.parseColor("#00C853"))
                setBackgroundColor(Color.parseColor("#CC000000"))
                setPadding(20, 10, 20, 10)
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
                x = Ui.dp(this@HsService, 12f)
                y = Ui.dp(this@HsService, 12f)
            }
            try {
                wm.addView(v, lp)
                fpsView = v
            } catch (_: Throwable) {}
        }
    }

    private fun release() {
        try { vd?.release() } catch (_: Throwable) {}
        try { reader?.close() } catch (_: Throwable) {}
        vd = null
        reader = null
        val p = proj
        proj = null
        try { p?.stop() } catch (_: Throwable) {}
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel("hs", "SAM", NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            ch.enableVibration(false)
            nm.createNotificationChannel(ch)
        }
        return NotificationCompat.Builder(this, "hs")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("SAM 5.12.3v")
            .setContentText("فعال")
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        hidePanel()
        release()
        for (v in dockViews) try { wm.removeView(v) } catch (_: Throwable) {}
        dockViews.clear()
        if (menuBtn != null) try { wm.removeView(menuBtn) } catch (_: Throwable) {}
        if (fpsView != null) try { wm.removeView(fpsView) } catch (_: Throwable) {}
        if (espView.parent != null) try { wm.removeView(espView) } catch (_: Throwable) {}
        th?.quitSafely()
        super.onDestroy()
    }

    private val actions = object : Panel.Actions {
        override fun flyNow() {}
        override fun ghostNow() {}
        override fun calibrate() {}
        override fun boost() {
            try {
                val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                for (p in packageManager.getInstalledPackages(0)) {
                    if (p.packageName != packageName) {
                        am.killBackgroundProcesses(p.packageName)
                    }
                }
            } catch (_: Throwable) {}
        }
        override fun close() { hidePanel() }
        override fun onRefreshEsp() { refreshEspView() }
        override fun onRefreshFps() { refreshFps() }
        override fun onDockRefresh() { refreshDock() }
    }
}
