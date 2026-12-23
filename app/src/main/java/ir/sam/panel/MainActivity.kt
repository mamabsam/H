package ir.sam.panel

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var cfg: Cfg
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var bigBtn: View
    private lateinit var st: TextView
    private var pend = false

    private val proj = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { r ->
        val d = r.data
        if (r.resultCode == RESULT_OK && d != null) {
            boot(r.resultCode, d)
        } else {
            toast(T.s("denied", cfg.lang))
            cfg.master = false
            pend = false
            refreshBtn()
            status()
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        cfg = Cfg(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                3
            )
        }
        ui()
    }

    override fun onResume() {
        super.onResume()
        if (!::cfg.isInitialized) return
        if (pend && cfg.master) {
            ui.postDelayed({ go() }, 500)
        }
        status()
    }

    override fun onRequestPermissionsResult(
        code: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(code, permissions, grantResults)
        if (code == 2 || code == 3) {
            ui.postDelayed({ go() }, 300)
        }
    }

    private fun ui() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(Ui.BG))
            setPadding(
                Ui.dp(this@MainActivity, 22f),
                Ui.dp(this@MainActivity, 54f),
                Ui.dp(this@MainActivity, 22f),
                Ui.dp(this@MainActivity, 18f)
            )
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root.addView(Ui.label(this, "SAM", 44f, "#FFFFFF", true))
        root.addView(Ui.label(this, T.s("author", cfg.lang), 13f, Ui.PINK, true))
        root.addView(Ui.label(this, T.s("ver", cfg.lang), 10f, Ui.GREY))

        val circleRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(
                Ui.dp(this@MainActivity, 16f),
                Ui.dp(this@MainActivity, 22f),
                Ui.dp(this@MainActivity, 16f),
                Ui.dp(this@MainActivity, 22f)
            )
        }
        bigBtn = View(this)
        bigBtn.layoutParams = LinearLayout.LayoutParams(
            Ui.dp(this@MainActivity, 96f),
            Ui.dp(this@MainActivity, 96f)
        )
        bigBtn.setBackgroundDrawable(
            Ui.round(this, 48f, if (cfg.master) Ui.GREEN else Ui.LINE)
        )
        bigBtn.setOnClickListener { master(!cfg.master) }
        circleRow.addView(bigBtn)

        val lbl = Ui.label(this, T.s("master", cfg.lang), 12f, "#FFFFFF", true)
        lbl.gravity = Gravity.CENTER
        lbl.setPadding(0, Ui.dp(this, 10f), 0, 0)
        circleRow.addView(lbl)
        root.addView(circleRow)

        st = Ui.label(this, "", 10f, Ui.DIM)
        root.addView(st)
        root.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                Ui.dp(this@MainActivity, 12f),
                Ui.dp(this@MainActivity, 8f),
                Ui.dp(this@MainActivity, 12f),
                Ui.dp(this@MainActivity, 8f)
            )
            setBackgroundDrawable(
                Ui.round(this@MainActivity, 16f, Ui.CARD, Ui.LINE)
            )
        }
        bar.addView(Ui.label(this, T.s("lang", cfg.lang), 10f, Ui.GREY))
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        bar.addView(chip("فارسی", cfg.lang == Lang.FA) { cfg.lang = Lang.FA; ui() })
        bar.addView(chip("EN", cfg.lang == Lang.EN) { cfg.lang = Lang.EN; ui() })
        root.addView(bar)

        val sv = ScrollView(this)
        sv.addView(root, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        setContentView(sv)
        status()
    }

    private fun refreshBtn() {
        if (!::bigBtn.isInitialized) return
        bigBtn.setBackgroundDrawable(
            Ui.round(this, 48f, if (cfg.master) Ui.GREEN else Ui.LINE)
        )
    }

    private fun chip(t: String, on: Boolean, tap: () -> Unit): TextView =
        Ui.label(this, t, 11f, "#FFFFFF").apply {
            gravity = Gravity.CENTER
            setPadding(
                Ui.dp(this@MainActivity, 14f),
                Ui.dp(this@MainActivity, 6f),
                Ui.dp(this@MainActivity, 14f),
                Ui.dp(this@MainActivity, 6f)
            )
            setBackgroundDrawable(
                Ui.round(this@MainActivity, 10f, if (on) Ui.PINK else Ui.CARD)
            )
            setOnClickListener { tap() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = Ui.dp(this@MainActivity, 6f) }
        }

    private fun master(on: Boolean) {
        cfg.master = on
        refreshBtn()
        if (!on) {
            pend = false
            stopService(Intent(this, SamPanelService::class.java))
            st.text = T.s("off", cfg.lang)
            return
        }
        pend = true
        go()
    }

    private fun go() {
        if (!pend || !cfg.master) return

        if (!Settings.canDrawOverlays(this)) {
            toast("اجازه نمایش روی برنامه‌ها را بدهید")
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
            return
        }

        if (AimAssistService.instance == null) {
            toast("سرویس SAM را در Accessibility فعال کنید")
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }

        if (Build.VERSION.SDK_INT >= 30) {
            if (!Environment.isExternalStorageManager()) {
                toast("اجازه دسترسی به فایل‌ها را بدهید")
                try {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                } catch (_: Throwable) {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
                return
            }
        } else {
            if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(
                    arrayOf(
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    ),
                    2
                )
                return
            }
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                3
            )
            return
        }

        pend = false
        val m = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        proj.launch(m.createScreenCaptureIntent())
    }

    private fun boot(code: Int, data: Intent) {
        ContextCompat.startForegroundService(
            this,
            Intent(this, SamPanelService::class.java).apply {
                putExtra("code", code)
                putExtra("data", data)
            }
        )
        toast(T.s("svc_on", cfg.lang))
        st.text = T.s("launching", cfg.lang)
        ui.postDelayed({ launchGame() }, 1000)
    }

    private fun launchGame() {
        for (p in arrayOf("com.dts.freefireth", "com.dts.freefiremax")) {
            try {
                val i = packageManager.getLaunchIntentForPackage(p)
                if (i != null) {
                    i.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                    startActivity(i)
                    ui.postDelayed({ finish() }, 700)
                    return
                }
            } catch (_: Throwable) {}
        }
        try {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=com.dts.freefireth")
                )
            )
        } catch (_: Throwable) {
            toast("Free Fire نصب نیست")
        }
    }

    private fun status() {
        if (!::st.isInitialized) return
        st.text = when {
            !cfg.master -> T.s("ready", cfg.lang)
            !Settings.canDrawOverlays(this) -> "مرحله ۱: اجازه نمایش"
            AimAssistService.instance == null -> "مرحله ۲: Accessibility"
            Build.VERSION.SDK_INT >= 30 &&
                !Environment.isExternalStorageManager() -> "مرحله ۳: دسترسی فایل"
            Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED -> "مرحله ۴: اعلان‌ها"
            else -> T.s("on", cfg.lang)
        }
    }

    private fun toast(t: String) {
        Toast.makeText(applicationContext, t, Toast.LENGTH_SHORT).show()
    }
}package ir.sam.panel

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var cfg: Cfg
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var bigBtn: View
    private lateinit var st: TextView
    private var pend = false

    private val proj = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { r ->
        val d = r.data
        if (r.resultCode == RESULT_OK && d != null) {
            boot(r.resultCode, d)
        } else {
            toast(T.s("denied", cfg.lang))
            cfg.master = false
            pend = false
            refreshBtn()
            status()
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        cfg = Cfg(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                3
            )
        }
        ui()
    }

    override fun onResume() {
        super.onResume()
        if (!::cfg.isInitialized) return
        if (pend && cfg.master) {
            ui.postDelayed({ go() }, 500)
        }
        status()
    }

    override fun onRequestPermissionsResult(
        code: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(code, permissions, grantResults)
        if (code == 2 || code == 3) {
            ui.postDelayed({ go() }, 300)
        }
    }

    private fun ui() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(Ui.BG))
            setPadding(
                Ui.dp(this@MainActivity, 22f),
                Ui.dp(this@MainActivity, 54f),
                Ui.dp(this@MainActivity, 22f),
                Ui.dp(this@MainActivity, 18f)
            )
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root.addView(Ui.label(this, "SAM", 44f, "#FFFFFF", true))
        root.addView(Ui.label(this, T.s("author", cfg.lang), 13f, Ui.PINK, true))
        root.addView(Ui.label(this, T.s("ver", cfg.lang), 10f, Ui.GREY))

        val circleRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(
                Ui.dp(this@MainActivity, 16f),
                Ui.dp(this@MainActivity, 22f),
                Ui.dp(this@MainActivity, 16f),
                Ui.dp(this@MainActivity, 22f)
            )
        }
        bigBtn = View(this)
        bigBtn.layoutParams = LinearLayout.LayoutParams(
            Ui.dp(this@MainActivity, 96f),
            Ui.dp(this@MainActivity, 96f)
        )
        bigBtn.setBackgroundDrawable(
            Ui.round(this, 48f, if (cfg.master) Ui.GREEN else Ui.LINE)
        )
        bigBtn.setOnClickListener { master(!cfg.master) }
        circleRow.addView(bigBtn)

        val lbl = Ui.label(this, T.s("master", cfg.lang), 12f, "#FFFFFF", true)
        lbl.gravity = Gravity.CENTER
        lbl.setPadding(0, Ui.dp(this, 10f), 0, 0)
        circleRow.addView(lbl)
        root.addView(circleRow)

        st = Ui.label(this, "", 10f, Ui.DIM)
        root.addView(st)
        root.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                Ui.dp(this@MainActivity, 12f),
                Ui.dp(this@MainActivity, 8f),
                Ui.dp(this@MainActivity, 12f),
                Ui.dp(this@MainActivity, 8f)
            )
            setBackgroundDrawable(
                Ui.round(this@MainActivity, 16f, Ui.CARD, Ui.LINE)
            )
        }
        bar.addView(Ui.label(this, T.s("lang", cfg.lang), 10f, Ui.GREY))
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        bar.addView(chip("فارسی", cfg.lang == Lang.FA) { cfg.lang = Lang.FA; ui() })
        bar.addView(chip("EN", cfg.lang == Lang.EN) { cfg.lang = Lang.EN; ui() })
        root.addView(bar)

        val sv = ScrollView(this)
        sv.addView(root, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        setContentView(sv)
        status()
    }

    private fun refreshBtn() {
        if (!::bigBtn.isInitialized) return
        bigBtn.setBackgroundDrawable(
            Ui.round(this, 48f, if (cfg.master) Ui.GREEN else Ui.LINE)
        )
    }

    private fun chip(t: String, on: Boolean, tap: () -> Unit): TextView =
        Ui.label(this, t, 11f, "#FFFFFF").apply {
            gravity = Gravity.CENTER
            setPadding(
                Ui.dp(this@MainActivity, 14f),
                Ui.dp(this@MainActivity, 6f),
                Ui.dp(this@MainActivity, 14f),
                Ui.dp(this@MainActivity, 6f)
            )
            setBackgroundDrawable(
                Ui.round(this@MainActivity, 10f, if (on) Ui.PINK else Ui.CARD)
            )
            setOnClickListener { tap() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = Ui.dp(this@MainActivity, 6f) }
        }

    private fun master(on: Boolean) {
        cfg.master = on
        refreshBtn()
        if (!on) {
            pend = false
            stopService(Intent(this, SamPanelService::class.java))
            st.text = T.s("off", cfg.lang)
            return
        }
        pend = true
        go()
    }

    private fun go() {
        if (!pend || !cfg.master) return

        if (!Settings.canDrawOverlays(this)) {
            toast("اجازه نمایش روی برنامه‌ها را بدهید")
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
            return
        }

        if (AimAssistService.instance == null) {
            toast("سرویس SAM را در Accessibility فعال کنید")
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }

        if (Build.VERSION.SDK_INT >= 30) {
            if (!Environment.isExternalStorageManager()) {
                toast("اجازه دسترسی به فایل‌ها را بدهید")
                try {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                } catch (_: Throwable) {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
                return
            }
        } else {
            if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(
                    arrayOf(
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    ),
                    2
                )
                return
            }
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                3
            )
            return
        }

        pend = false
        val m = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        proj.launch(m.createScreenCaptureIntent())
    }

    private fun boot(code: Int, data: Intent) {
        ContextCompat.startForegroundService(
            this,
            Intent(this, SamPanelService::class.java).apply {
                putExtra("code", code)
                putExtra("data", data)
            }
        )
        toast(T.s("svc_on", cfg.lang))
        st.text = T.s("launching", cfg.lang)
        ui.postDelayed({ launchGame() }, 1000)
    }

    private fun launchGame() {
        for (p in arrayOf("com.dts.freefireth", "com.dts.freefiremax")) {
            try {
                val i = packageManager.getLaunchIntentForPackage(p)
                if (i != null) {
                    i.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                    startActivity(i)
                    ui.postDelayed({ finish() }, 700)
                    return
                }
            } catch (_: Throwable) {}
        }
        try {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=com.dts.freefireth")
                )
            )
        } catch (_: Throwable) {
            toast("Free Fire نصب نیست")
        }
    }

    private fun status() {
        if (!::st.isInitialized) return
        st.text = when {
            !cfg.master -> T.s("ready", cfg.lang)
            !Settings.canDrawOverlays(this) -> "مرحله ۱: اجازه نمایش"
            AimAssistService.instance == null -> "مرحله ۲: Accessibility"
            Build.VERSION.SDK_INT >= 30 &&
                !Environment.isExternalStorageManager() -> "مرحله ۳: دسترسی فایل"
            Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED -> "مرحله ۴: اعلان‌ها"
            else -> T.s("on", cfg.lang)
        }
    }

    private fun toast(t: String) {
        Toast.makeText(applicationContext, t, Toast.LENGTH_SHORT).show()
    }
}
