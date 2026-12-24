package ir.sam.panel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri

enum class Lang { FA, EN }

object T {
    fun s(k: String, l: Lang): String = when (l) {
        Lang.FA -> fa[k] ?: k
        Lang.EN -> en[k] ?: k
    }

    private val fa = mapOf(
        "author" to "مدیریت: محمد سام ملکزاده",
        "ver" to "نسخه 5.12.3v",
        "master" to "روشن / خاموش",
        "master_sub" to "با روشن شدن، بازی باز و پنل بالا می‌آید",
        "lang" to "زبان",
        "ready" to "آماده",
        "on" to "SAM فعال است",
        "off" to "خاموش",
        "close" to "✕",
        "launching" to "ورود به بازی…",
        "svc_on" to "روشن شد",
        "denied" to "اجازه داده نشد",
        "need_ov" to "اجازه نمایش لازم است",
        "need_acc" to "دسترس‌پذیری لازم است",
        "need_file" to "دسترسی فایل لازم است",
        "need_notif" to "اجازه اعلان لازم است"
    )

    private val en = mapOf(
        "author" to "Managed by Mohammad Sam Malekzadeh",
        "ver" to "v5.12.3",
        "master" to "ON / OFF",
        "master_sub" to "Launches game and panel",
        "lang" to "Language",
        "ready" to "Ready",
        "on" to "SAM is live",
        "off" to "Off",
        "close" to "✕",
        "launching" to "Launching…",
        "svc_on" to "Enabled",
        "denied" to "Denied",
        "need_ov" to "Overlay required",
        "need_acc" to "Accessibility required",
        "need_file" to "File access required",
        "need_notif" to "Notification permission required"
    )
}

class Cfg(ctx: Context) {
    private val sp = ctx.applicationContext
        .getSharedPreferences("sam_cfg", Context.MODE_PRIVATE)

    var lang: Lang
        get() = if (sp.getString("lang", "fa") == "en") Lang.EN else Lang.FA
        set(v) = sp.edit().putString("lang", if (v == Lang.EN) "en" else "fa").apply()

    var master: Boolean
        get() = sp.getBoolean("master", false)
        set(v) = sp.edit().putBoolean("master", v).apply()

    var hs: Boolean
        get() = sp.getBoolean("hs", true)
        set(v) = sp.edit().putBoolean("hs", v).apply()

    var esp: Boolean
        get() = sp.getBoolean("esp", true)
        set(v) = sp.edit().putBoolean("esp", v).apply()

    var espRange: Int
        get() = sp.getInt("esp_range", 1)
        set(v) = sp.edit().putInt("esp_range", v.coerceIn(0, 2)).apply()

    var freeze: Boolean
        get() = sp.getBoolean("freeze", false)
        set(v) = sp.edit().putBoolean("freeze", v).apply()

    var ghost: Boolean
        get() = sp.getBoolean("ghost", false)
        set(v) = sp.edit().putBoolean("ghost", v).apply()

    var flyNormal: Boolean
        get() = sp.getBoolean("fly_normal", false)
        set(v) = sp.edit().putBoolean("fly_normal", v).apply()

    var flyCar: Boolean
        get() = sp.getBoolean("fly_car", false)
        set(v) = sp.edit().putBoolean("fly_car", v).apply()

    var sniperOn: Boolean
        get() = sp.getBoolean("sniper_on", false)
        set(v) = sp.edit().putBoolean("sniper_on", v).apply()

    var havocOn: Boolean
        get() = sp.getBoolean("havoc_on", false)
        set(v) = sp.edit().putBoolean("havoc_on", v).apply()

    var recoilOn: Boolean
        get() = sp.getBoolean("recoil_on", false)
        set(v) = sp.edit().putBoolean("recoil_on", v).apply()

    var tapFire: Boolean
        get() = sp.getBoolean("tapfire", true)
        set(v) = sp.edit().putBoolean("tapfire", v).apply()

    var smooth: Boolean
        get() = sp.getBoolean("smooth", true)
        set(v) = sp.edit().putBoolean("smooth", v).apply()

    var crouch: Boolean
        get() = sp.getBoolean("crouch", true)
        set(v) = sp.edit().putBoolean("crouch", v).apply()

    var weapon: Int
        get() = sp.getInt("weapon", 0)
        set(v) = sp.edit().putInt("weapon", v.coerceIn(0, 4)).apply()

    var gemsOn: Boolean
        get() = sp.getBoolean("gems_on", true)
        set(v) = sp.edit().putBoolean("gems_on", v).apply()

    var gems: Int
        get() = sp.getInt("gems", 99999)
        set(v) = sp.edit().putInt("gems", v).apply()

    var gemWrite: Boolean
        get() = sp.getBoolean("gem_write", false)
        set(v) = sp.edit().putBoolean("gem_write", v).apply()

    var coinsOn: Boolean
        get() = sp.getBoolean("coins_on", true)
        set(v) = sp.edit().putBoolean("coins_on", v).apply()

    var coins: Int
        get() = sp.getInt("coins", 999999)
        set(v) = sp.edit().putInt("coins", v).apply()

    var coinWrite: Boolean
        get() = sp.getBoolean("coin_write", false)
        set(v) = sp.edit().putBoolean("coin_write", v).apply()

    var healthOn: Boolean
        get() = sp.getBoolean("health_on", false)
        set(v) = sp.edit().putBoolean("health_on", v).apply()

    var rootOn: Boolean
        get() = sp.getBoolean("root_on", false)
        set(v) = sp.edit().putBoolean("root_on", v).apply()

    var autoResolve: Boolean
        get() = sp.getBoolean("auto_resolve", true)
        set(v) = sp.edit().putBoolean("auto_resolve", v).apply()

    var speedOn: Boolean
        get() = sp.getBoolean("speed_on", false)
        set(v) = sp.edit().putBoolean("speed_on", v).apply()

    var hoverOn: Boolean
        get() = sp.getBoolean("hover_on", false)
        set(v) = sp.edit().putBoolean("hover_on", v).apply()

    var fpsBooster: Boolean
        get() = sp.getBoolean("fps_booster", false)
        set(v) = sp.edit().putBoolean("fps_booster", v).apply()

    var fpsCounter: Boolean
        get() = sp.getBoolean("fps_counter", false)
        set(v) = sp.edit().putBoolean("fps_counter", v).apply()

    var dot: Boolean
        get() = sp.getBoolean("dot", true)
        set(v) = sp.edit().putBoolean("dot", v).apply()

    var dotSize: Int
        get() = sp.getInt("dot_size", 22)
        set(v) = sp.edit().putInt("dot_size", v.coerceIn(12, 46)).apply()

    var wasted: Int
        get() = sp.getInt("wasted", 50)
        set(v) = sp.edit().putInt("wasted", v.coerceIn(0, 100)).apply()

    var jumpDist: Int
        get() = sp.getInt("jdist", 110)
        set(v) = sp.edit().putInt("jdist", v.coerceIn(50, 250)).apply()

    var pxPerDp: Float
        get() = sp.getFloat("pxdp", 0f)
        set(v) = sp.edit().putFloat("pxdp", v).apply()

    var learned: Float
        get() = sp.getFloat("learn", 0f)
        set(v) = sp.edit().putFloat("learn", v).apply()

    var speedMul: Int
        get() = sp.getInt("speed_mul", 115)
        set(v) = sp.edit().putInt("speed_mul", v.coerceIn(105, 120)).apply()

    var dockMask: String
        get() = sp.getString("dock_mask", ALL) ?: ALL
        set(v) = sp.edit().putString("dock_mask", v).apply()

    fun dockOn(k: String) = dockMask.split(',').contains(k)

    fun setDock(k: String, on: Boolean) {
        val s = dockMask.split(',').filter { it.isNotBlank() }.toMutableSet()
        if (on) s.add(k) else s.remove(k)
        dockMask = s.joinToString(",")
    }

    companion object {
        const val ALL = "freeze,ghost,fly,fly_car"
    }
}

class CodeBank(private val ctx: Context) {
    private val sp = ctx.applicationContext
        .getSharedPreferences("sam_codes", Context.MODE_PRIVATE)

    init { seed() }

    private fun seed() {
        if (sp.getBoolean("seeded", false)) return
        val base = listOf(
            "S9QK2L6VP3MR", "FM6N1B8V3C4X", "FFR4G3HM5YJN", "ZZZ76NT3PDSH",
            "BR43FMAPYEZZ", "H8YCAJDUDKQ9", "JDI3SX5NMJ64V", "FFSGT7KSBHD82",
            "B1FCCUIDN68YT", "FTEYR56AYTWRFVR", "FFM8P2KLR4VN", "FZ5X1C7V9B2N"
        )
        sp.edit().putString("list", base.joinToString("\n") { "$it|0" })
            .putBoolean("seeded", true).apply()
    }

    fun all(): List<Pair<String, Boolean>> {
        val raw = sp.getString("list", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split('\n').filter { it.isNotBlank() }.map {
            val p = it.split('|')
            p[0] to (p.getOrNull(1) == "1")
        }
    }

    fun add(c: String) {
        val v = c.trim().uppercase()
        if (v.length < 6 || all().any { it.first == v }) return
        save(all() + (v to false))
    }

    fun remove(c: String) = save(all().filterNot { it.first == c })
    fun toggle(c: String) = save(all().map { if (it.first == c) it.first to !it.second else it })

    private fun save(l: List<Pair<String, Boolean>>) {
        sp.edit().putString("list", l.joinToString("\n") {
            "${it.first}|${if (it.second) 1 else 0}"
        }).apply()
    }

    fun redeem(c: String) {
        if (c.isNotBlank()) {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("code", c))
            toggle(c)
        }
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://reward.ff.garena.com"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Throwable) {}
    }
}
