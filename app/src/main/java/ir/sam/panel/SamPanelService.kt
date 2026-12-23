package ir.sam.panel

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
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
import android.os.Process
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlin.math.abs
import kotlin.math.max

class SamPanelService : Service(), Panel.Host {

    private lateinit var wm: WindowManager
    private lateinit var cfg: Cfg
    private var proj: MediaProjection? = null
    private var reader: ImageReader? = null
    private var vd: VirtualDisplay? = null
    private var th: HandlerThread? = null
    private var wk: Handler? = null
    private val ui = Handler(Looper.getMainLooper())

    private lateinit var head: HeadLock
    private lateinit var esp: EspEngine
    private lateinit var espView: EspView
    private lateinit var dot: CrosshairView
    private lateinit var macro: MacroEngine
    private lateinit var fly: FlyEngine
    private lateinit var health: HealthRegen
    private lateinit var sniper: SniperLock
    private lateinit var havoc: HavocDouble
    private lateinit var recoil: RecoilComp
    private lateinit var gems: GemsOverlay
    private lateinit var coins: GemsOverlay
    private lateinit var bank: CodeBank
    private lateinit var root: RootBridge
    private lateinit var net: NetInfo
    private lateinit var vpnBadge: VpnBadge
    private lateinit var fpsView: FpsView
    private lateinit var fpsCounter: FpsCounter
    private lateinit var fpsBooster: FpsBooster

    private var dock: View? = null
    private var panel: View? = null
    private var bannerV: TextView? = null
    private var dx = 0
    private var dy = 0
    private var busy = false
    private var espTick = 0
    private var cs = 0
    private var strip: IntArray? = null
    private var srows = 0
    private var scol = 0
    private var lastShotCheck = 0L
    private var lastGameCheck = 0L
    private var lastBoost = 0L

    fun windowManager(): WindowManager = wm
    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        cfg = Cfg(this)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        head = HeadLock(this, cfg)
        esp = EspEngine()
        espView = EspView(this)
        dot = CrosshairView(this)
        dot.setRadius(cfg.dotSize.toFloat())
        macro = MacroEngine(this, cfg)
        fly = FlyEngine(this, cfg)
        health = HealthRegen(this, cfg)
        sniper = SniperLock(this, cfg)
        havoc = HavocDouble(this, cfg)
        recoil = RecoilComp(this, cfg)
        gems = GemsOverlay(this)
        coins = GemsOverlay(this)
        bank = CodeBank(this)
        root = RootBridge(cfg)
        net = NetInfo()
        vpnBadge = VpnBadge(this, net)
        fpsView = FpsView(this)
        fpsCounter = FpsCounter()
        fpsBooster = FpsBooster(this)
        dx = Ui.dp(this, 8f)
        dy = Ui.dp(this, 140f)
        th = HandlerThread("sam", Process.THREAD_PRIORITY_URGENT_DISPLAY).also { it.start() }
        wk = Handler(th!!.looper)
    }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        val n = note()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NID, n,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NID, n,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NID, n)
        }

        val code = i?.getIntExtra("code", 0) ?: 0
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33)
            i?.getParcelableExtra("data", Intent::class.java)
        else @Suppress("DEPRECATION") i?.getParcelableExtra("data")

        if (reader == null && code != 0 && data != null) capture(code, data)
        if (espView.parent == null) add(espView)
        if (cfg.dot && dot.parent == null) add(dot)
        if (dock == null) buildDock()
        macro.setFreeze(cfg.freeze)
        macro.setGhost(cfg.ghost)
        if (cfg.flyNormal) fly.startNormal()
        refreshGems()
        refreshFps()
        vpnBadge.start()
        if (cfg.fpsBooster) {
            Thread { fpsBooster.boost() }.start()
        }
        if (cfg.rootOn) ui.post { attach() }
        return START_STICKY
    }

    private fun add(v: View) {
        try {
            wm.addView(v, WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ))
        } catch (_: Throwable) {}
    }

    private fun capture(code: Int, data: Intent) {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val p = try {
            mgr.getMediaProjection(code, data)
        } catch (_: Throwable) {
            null
        } ?: return
        proj = p
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { release() }
        }, wk)
        val dm = resources.displayMetrics
        val w = max(128, dm.widthPixels / SCALE)
        val h = max(128, dm.heightPixels / SCALE)
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3)
        reader = r
        vd = try {
            p.createVirtualDisplay(
                "sam", w, h, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                r.surface, null, wk
            )
        } catch (_: Throwable) {
            null
        }
        r.setOnImageAvailableListener({ ir ->
            val img = try {
                ir.acquireLatestImage()
            } catch (_: Throwable) {
                null
            } ?: return@setOnImageAvailableListener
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
        if (abs(now - ts) > 300L) return

        fpsCounter.onFrame(now)
        if (cfg.fpsCounter) {
            val f = fpsCounter.current()
            ui.post { fpsView.set(f) }
        }

        val pl = img.planes[0]
        val f = Frame(pl.buffer, img.width, img.height, pl.rowStride)
        if (cs == 1) {
            grab(f)
            return
        }
        if (cs == 2) {
            finish(f)
            return
        }
        busy = true
        try {
            head.onFrame(f, now)
            if (cfg.speedOn && root.ready) root.applySpeed(cfg.speedMul / 100f)
            if (cfg.hoverOn && root.ready) {
                val lp = root.addr("local_pos")
                if (lp != 0L) root.hoverStep(lp)
            }
            if (cfg.flyCar) fly.startCar(esp, f)
            if (cfg.sniperOn) sniper.onFrame(f, esp)
            if (cfg.healthOn && now - lastShotCheck > 300L) {
                lastShotCheck = now
                health.onShot()
            }
            espTick++
            if (cfg.esp) {
                if (espTick % 2 == 0) {
                    esp.configure(cfg.espRange, f.w)
                    val sc = resources.displayMetrics.widthPixels.toFloat() / f.w
                    val b = esp.scan(f, sc)
                    ui.post { if (cfg.esp) espView.submit(b) else espView.clear() }
                }
            } else {
                ui.post { espView.clear() }
            }
            if (now - lastGameCheck > 2000L) {
                lastGameCheck = now
                if (cfg.autoResolve && cfg.rootOn && root.ready && !root.hasAddrs()) {
                    Thread { root.resolve() }.start()
                }
            }
            if (cfg.fpsBooster && now - lastBoost > 30000L) {
                lastBoost = now
                Thread { fpsBooster.boost() }.start()
            }
        } finally {
            busy = false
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

    private fun overlay(touch: Boolean) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        (if (touch) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    )

    private fun buildDock() {
        val old = dock
        if (old != null) {
            val l = old.layoutParams as? WindowManager.LayoutParams
            if (l != null) {
                dx = l.x
                dy = l.y
            }
            try { wm.removeView(old) } catch (_: Throwable) {}
            dock = null
        }
        val keys = cfg.dockMask.split(',').filter { it.isNotBlank() }
        val d = Dock(this, cfg, keys, { id, on -> onDock(id, on) }, { togglePanel() })
        val (v, l) = d.build(dx, dy)
        dock = v
        try { wm.addView(v, l) } catch (_: Throwable) {}
    }

    fun moveDock() {
        val d = dock ?: return
        val l = d.layoutParams as? WindowManager.LayoutParams ?: return
        try { wm.updateViewLayout(d, l) } catch (_: Throwable) {}
    }

    private fun onDock(id: String, on: Boolean) {
        when (id) {
            "hs" -> {
                cfg.hs = on
                head.reset()
            }
            "esp" -> {
                cfg.esp = on
                if (!on) {
                    esp.reset()
                    espView.clear()
                }
            }
            "freeze" -> {
                cfg.freeze = on
                freeze(on)
            }
            "ghost" -> {
                cfg.ghost = on
                macro.setGhost(on)
            }
            "gems" -> {
                cfg.gemsOn = on
                refreshGems()
            }
            "coins" -> {
                cfg.coinsOn = on
                refreshGems()
            }
            "health" -> {
                cfg.healthOn = on
                healthToggle(on)
            }
            "fly" -> {
                cfg.flyNormal = on
                flyNormalToggle(on)
            }
            "fly_car" -> {
                cfg.flyCar = on
                flyCarToggle(on)
            }
            "boost" -> boost()
        }
        buildDock()
    }

    private fun togglePanel() {
        if (panel != null) closePanel() else openPanel()
    }

    private fun openPanel() {
        if (panel != null) return
        val p = Panel(this, cfg, this).build()
        val l = overlay(true).apply {
            width = Ui.dp(this@SamPanelService, 258f)
            height = WindowManager.LayoutParams.WRAP_CONTENT
            gravity = Gravity.TOP or Gravity.START
            x = Ui.dp(this@SamPanelService, 58f)
            y = Ui.dp(this@SamPanelService, 120f)
        }
        panel = p
        try { wm.addView(p, l) } catch (_: Throwable) {}
    }

    override fun closePanel() {
        val p = panel ?: return
        panel = null
        try { wm.removeView(p) } catch (_: Throwable) {}
    }

    private fun banner(t: String) {
        ui.post {
            val b = bannerV
            if (b != null) {
                b.text = t
                return@post
            }
            val v = TextView(this).apply {
                text = t
                setTextColor(Color.WHITE)
                textSize = 11f
                setPadding(
                    Ui.dp(this@SamPanelService, 14f),
                    Ui.dp(this@SamPanelService, 6f),
                    Ui.dp(this@SamPanelService, 14f),
                    Ui.dp(this@SamPanelService, 6f)
                )
                setBackgroundDrawable(Ui.round(this@SamPanelService, 18f, "#D9111111"))
            }
            val l = overlay(false).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = Ui.dp(this@SamPanelService, 26f)
            }
            try {
                wm.addView(v, l)
                bannerV = v
            } catch (_: Throwable) {}
            ui.postDelayed({
                val b2 = bannerV ?: return@postDelayed
                bannerV = null
                try { wm.removeView(b2) } catch (_: Throwable) {}
            }, 1600)
        }
    }

    private fun attach() {
        val pkg = getGamePackage()
        if (pkg.isEmpty()) return
        Thread {
            val ok = root.attach(pkg)
            if (ok) root.resolve()
            banner(if (ok) "ROOT OK" else "ROOT X")
        }.start()
    }

    override fun rootToggle(on: Boolean) {
        cfg.rootOn = on
        if (on) attach() else root.detach()
    }

    override fun resolve() {
        Thread { banner("SIG ${root.resolve()}") }.start()
    }

    override fun hover(on: Boolean) { cfg.hoverOn = on }
    override fun speed(on: Boolean) { cfg.speedOn = on }

    override fun freeze(on: Boolean) {
        macro.setFreeze(on)
        if (!on) {
            root.freeze(false)
            return
        }
        ui.postDelayed({ root.freeze(true) }, 100)
        ui.postDelayed({ root.freeze(false) }, 2600)
    }

    override fun gemWrite(on: Boolean) {
        cfg.gemWrite = on
        if (!on) return
        if (!root.ready) {
            banner(T.s("gem_root_needed", cfg.lang))
            return
        }
        val a = root.addr("gem_value")
        if (a == 0L) {
            banner(T.s("gem_offset_missing", cfg.lang))
            return
        }
        Thread {
            val ok = root.writeInt("gem_value", cfg.gems)
            banner(if (ok) T.s("gem_written", cfg.lang) else T.s("gem_offset_missing", cfg.lang))
        }.start()
    }

    override fun coinWrite(on: Boolean) {
        cfg.coinWrite = on
        if (!on) return
        if (!root.ready) {
            banner(T.s("coin_root_needed", cfg.lang))
            return
        }
        val a = root.addr("coin_value")
        if (a == 0L) {
            banner(T.s("gem_offset_missing", cfg.lang))
            return
        }
        Thread {
            val ok = root.writeInt("coin_value", cfg.coins)
            banner(if (ok) T.s("coin_written", cfg.lang) else T.s("gem_offset_missing", cfg.lang))
        }.start()
    }

    override fun calibrate() {
        if (reader == null) {
            banner("NO CAP")
            return
        }
        cs = 1
        ui.postDelayed({
            if (cs != 1) return@postDelayed
            val dm = resources.displayMetrics
            AimAssistService.swipe(
                dm.widthPixels * 0.8f,
                dm.heightPixels * 0.56f,
                0f,
                -Ui.dp(this, 24f).toFloat(),
                130
            )
            cs = 2
            ui.postDelayed({
                if (cs == 2) {
                    cs = 0
                    banner("CAL X")
                }
            }, 1400)
        }, 110)
    }

    private fun grab(f: Frame) {
        val col = (f.w * 0.86f).toInt().coerceIn(0, f.w - 1)
        val y0 = (f.h * 0.28f).toInt()
        val y1 = (f.h * 0.72f).toInt()
        val rows = y1 - y0
        if (rows < 12) return
        val a = IntArray(rows)
        for (i in 0 until rows) a[i] = f.lum(col, y0 + i)
        strip = a
        srows = rows
        scol = col
        cs = 0
        ui.postDelayed({
            if (strip != null && cs == 0) cs = 2
        }, 400)
    }

    private fun finish(f: Frame) {
        val a = strip ?: return
        val col = scol.coerceIn(0, f.w - 1)
        val y0 = (f.h * 0.28f).toInt()
        var bd = 0
        var bs = Int.MAX_VALUE
        for (dyy in -40..40) {
            var sad = 0
            var n = 0
            var i = 4
            while (i < srows - 4) {
                val yb = y0 + i + dyy
                if (yb in 0 until f.h) {
                    sad += abs(a[i] - f.lum(col, yb))
                    n++
                }
                i += 2
            }
            if (n > srows / 3 && sad / n < bs) {
                bs = sad / n
                bd = dyy
            }
        }
        cs = 0
        strip = null
        if (bs > 30) {
            banner("CAL X")
            return
        }
        if (abs(bd) < 0.5f) {
            banner("CAL X")
            return
        }
        val px = (abs(bd).toFloat() * SCALE) / 24f
        if (px < 0.4f || px > 14f) {
            banner("CAL X")
            return
        }
        cfg.pxPerDp = px
        banner("CAL OK")
    }

    override fun boost() {
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            for (p in packageManager.getInstalledPackages(0)) {
                if (p.packageName != packageName) {
                    am.killBackgroundProcesses(p.packageName)
                }
            }
        } catch (_: Throwable) {}
        try { cacheDir.deleteRecursively() } catch (_: Throwable) {}
        banner("BOOST OK")
    }

    override fun flyNow() = macro.fly { banner("FLY") }
    override fun ghostNow() = macro.ghostOnce()
    override fun redeem() = bank.redeem("")
    override fun codes() = bank.all()
    override fun addCode(c: String) = bank.add(c)
    override fun removeCode(c: String) = bank.remove(c)
    override fun redeemCode(c: String) {
        bank.redeem(c)
        banner("CODE")
    }

    override fun flyNormalToggle(on: Boolean) {
        cfg.flyNormal = on
        if (on) fly.startNormal() else fly.stopNormal()
        buildDock()
    }

    override fun flyCarToggle(on: Boolean) {
        cfg.flyCar = on
        if (!on) fly.stopCar()
        buildDock()
    }

    override fun healthToggle(on: Boolean) {
        cfg.healthOn = on
        if (!on) health.stop()
        buildDock()
    }

    override fun sniperToggle(on: Boolean) {
        cfg.sniperOn = on
        if (!on) sniper.reset()
    }

    override fun havocToggle(on: Boolean) {
        cfg.havocOn = on
        if (on) {
            Thread {
                while (cfg.havocOn) {
                    havoc.fireBurst()
                    Thread.sleep(120)
                }
            }.start()
        } else {
            havoc.stop()
        }
    }

    override fun recoilToggle(on: Boolean) {
        cfg.recoilOn = on
        if (!on) recoil.stop()
    }

    override fun fpsBoosterToggle(on: Boolean) {
        cfg.fpsBooster = on
        if (on) {
            Thread { fpsBooster.boost() }.start()
            banner("FPS BOOST ON")
        } else {
            banner("FPS BOOST OFF")
        }
    }

    override fun fpsCounterToggle(on: Boolean) {
        cfg.fpsCounter = on
        refreshFps()
    }

    override fun setDock(k: String, on: Boolean) {
        cfg.setDock(k, on)
        if (!on) when (k) {
            "freeze" -> {
                cfg.freeze = false
                freeze(false)
            }
            "ghost" -> {
                cfg.ghost = false
                macro.setGhost(false)
            }
            "esp" -> {
                cfg.esp = false
                esp.reset()
                espView.clear()
            }
            "gems" -> {
                cfg.gemsOn = false
                refreshGems()
            }
            "coins" -> {
                cfg.coinsOn = false
                refreshGems()
            }
            "health" -> {
                cfg.healthOn = false
                health.stop()
            }
            "fly" -> {
                cfg.flyNormal = false
                fly.stopNormal()
            }
            "fly_car" -> {
                cfg.flyCar = false
                fly.stopCar()
            }
        }
        buildDock()
    }

    override fun dockOn(k: String) = cfg.dockOn(k)

    override fun netInfo(): List<Pair<String, String>> = listOf(
        T.s("conn_type", cfg.lang) to net.getConnectionType(this),
        T.s("carrier", cfg.lang) to net.getCarrierName(this),
        T.s("wifi_info", cfg.lang) to net.getWifiInfo(this),
        T.s("ip", cfg.lang) to net.getIpAddress(),
        T.s("vpn", cfg.lang) to if (net.isVpnActive(this)) "ON" else "OFF",
        T.s("proxy", cfg.lang) to if (net.isProxyActive(this)) "ON" else "OFF"
    )

    override fun gameState(): List<Pair<String, String>> = listOf(
        T.s("game_running", cfg.lang) to if (isGameRunning()) "YES" else "NO",
        T.s("game_foreground", cfg.lang) to if (isGameForeground()) "YES" else "NO",
        "PID" to getGamePid().toString(),
        "PKG" to getGamePackage(),
        "VER" to getGameVersion()
    )

    override fun gameScan(): List<Pair<String, String>> {
        val pkg = getGamePackage()
        val result = mutableListOf<Pair<String, String>>()
        if (pkg.isEmpty()) {
            result.add("GAME" to "NOT FOUND")
            return result
        }
        val cachePath = "/sdcard/Android/data/$pkg/cache"
        val obbPath = "/sdcard/Android/obb/$pkg"
        val dataPath = "/data/data/$pkg"
        val cacheSize = root.shell("du -sh $cachePath 2>/dev/null")
            .trim().substringBefore('\t').substringBefore(' ')
        val obbSize = root.shell("du -sh $obbPath 2>/dev/null")
            .trim().substringBefore('\t').substringBefore(' ')
        val fileCount = root.shell(
            "find /sdcard/Android/data/$pkg -type f 2>/dev/null | wc -l"
        ).trim()
        val dataSize = if (root.ready)
            root.shell("du -sh $dataPath 2>/dev/null")
                .trim().substringBefore('\t').substringBefore(' ')
        else "ROOT?"
        result.add(T.s("scan_cache", cfg.lang) to cacheSize.ifBlank { "N/A" })
        result.add(T.s("scan_obb", cfg.lang) to obbSize.ifBlank { "N/A" })
        result.add(T.s("scan_files", cfg.lang) to fileCount.ifBlank { "0" })
        result.add(T.s("scan_data", cfg.lang) to dataSize.ifBlank { "N/A" })
        return result
    }

    fun isGameRunning(): Boolean = getGamePid() > 0

    fun isGameForeground(): Boolean {
        return try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            for (p in am.runningAppProcesses ?: emptyList()) {
                if (p.processName.startsWith("com.dts.freefire") &&
                    p.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
                ) return true
            }
            false
        } catch (_: Throwable) { false }
    }

    fun getGamePid(): Int {
        val pkg = getGamePackage()
        if (pkg.isEmpty()) return 0
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            for (p in am.runningAppProcesses ?: emptyList()) {
                if (p.processName == pkg) return p.pid
            }
        } catch (_: Throwable) {}
        return if (root.ready) root.pid else 0
    }

    fun getGamePackage(): String =
        listOf("com.dts.freefireth", "com.dts.freefiremax")
            .firstOrNull { packageManager.getLaunchIntentForPackage(it) != null } ?: ""

    fun getGameVersion(): String {
        val pkg = getGamePackage()
        if (pkg.isEmpty()) return "-"
        return try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(pkg, 0).versionName ?: "-"
        } catch (_: Throwable) { "-" }
    }

    override fun refreshEsp() {
        if (!cfg.esp) {
            esp.reset()
            espView.clear()
        }
    }

    override fun refreshDot() {
        dot.setRadius(cfg.dotSize.toFloat())
        val ex = dot.parent != null
        if (cfg.dot && !ex) add(dot)
        if (!cfg.dot && ex) try { wm.removeView(dot) } catch (_: Throwable) {}
    }

    override fun refreshGems() {
        val ex = gems.view()
        if (!cfg.gemsOn) {
            if (ex != null) try { wm.removeView(ex) } catch (_: Throwable) {}
            gems.reset()
        } else {
            gems.set(cfg.gems)
            if (ex == null) {
                val v = gems.build()
                gems.set(cfg.gems)
                val l = overlay(false).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    y = Ui.dp(this@SamPanelService, 58f)
                }
                try { wm.addView(v, l) } catch (_: Throwable) {}
            }
        }
        val cex = coins.view()
        if (!cfg.coinsOn) {
            if (cex != null) try { wm.removeView(cex) } catch (_: Throwable) {}
            coins.reset()
        } else {
            coins.set(cfg.coins)
            if (cex == null) {
                val v = coins.build()
                coins.set(cfg.coins)
                val l = overlay(false).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    y = Ui.dp(this@SamPanelService, 92f)
                }
                try { wm.addView(v, l) } catch (_: Throwable) {}
            }
        }
    }

    private fun refreshFps() {
        val ex = fpsView.view()
        if (!cfg.fpsCounter) {
            if (ex != null) try { wm.removeView(ex) } catch (_: Throwable) {}
            fpsView.reset()
            return
        }
        if (ex == null) {
            val v = fpsView.build()
            val l = overlay(false).apply {
                gravity = Gravity.TOP or Gravity.START
                x = Ui.dp(this@SamPanelService, 8f)
                y = Ui.dp(this@SamPanelService, 8f)
            }
            try { wm.addView(v, l) } catch (_: Throwable) {}
        }
    }

    override fun setLang(l: Lang) {
        cfg.lang = l
        buildDock()
        closePanel()
        ui.postDelayed({ openPanel() }, 80)
    }

    override fun status() = when {
        !AimAssistService.ready -> T.s("st_noacc", cfg.lang)
        reader == null -> T.s("st_nocap", cfg.lang)
        else -> T.s("st_ready", cfg.lang)
    }

    private fun note(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CH, "SAM", NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            ch.enableVibration(false)
            ch.setSound(null, null)
            nm.createNotificationChannel(ch)
        }
        return NotificationCompat.Builder(this, CH)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("SAM")
            .setContentText(T.s("on", cfg.lang))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        macro.stopAll()
        fly.stopNormal()
        fly.stopCar()
        health.stop()
        sniper.reset()
        havoc.stop()
        recoil.stop()
        vpnBadge.stop()
        closePanel()
        root.detach()
        for (v in listOfNotNull(
            dock, bannerV, gems.view(), coins.view(), espView, dot, fpsView.view()
        )) {
            try { wm.removeView(v) } catch (_: Throwable) {}
        }
        dock = null
        bannerV = null
        release()
        th?.quitSafely()
        super.onDestroy()
    }

    companion object {
        const val SCALE = 4
        private const val NID = 1406
        private const val CH = "sam"
    }
}
