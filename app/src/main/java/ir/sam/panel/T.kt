package ir.sam.panel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri

enum class Lang { FA, EN }

object T {
    private val fa = mapOf(
        "author" to "مدیریت: محمد سام ملکزاده",
        "ver" to "نسخه ۴.۹",
        "master" to "روشن / خاموش کل",
        "master_sub" to "با روشن شدن، بازی باز و پنل بالا می‌آید",
        "lang" to "زبان",
        "need_ov" to "اجازه نمایش لازم است",
        "need_acc" to "دسترس‌پذیری لازم است",
        "ready" to "آماده",
        "on" to "SAM فعال است",
        "off" to "خاموش",
        "close" to "✕",
        "aim" to "هدف‌گیری",
        "aim_sub" to "قفل سر و کنترل تیر",
        "hs" to "قفل سر",
        "hs_sub" to "روی بدن قرمز، کراس‌هیر رو به سمت سر می‌کشه و نگه می‌داره",
        "wasted" to "نسبت wasted",
        "wasted_sub" to "یک در میان: سر، سینه",
        "tapfire" to "تیر تک",
        "tapfire_sub" to "تک‌ضربه بدون پراکندگی. تأخیر تصادفی ۲۰-۶۰ms",
        "smooth" to "تیر نرم",
        "smooth_sub" to "حرکت آروم و کوتاه کراس‌هیر",
        "crouch" to "کراچ خودکار",
        "crouch_sub" to "۷۰٪ مواقع بعد از قفل، کراچ می‌کنه",
        "weapon" to "سلاح",
        "w_ar" to "آر",
        "w_smg" to "اس‌ام‌جی",
        "w_snip" to "اسنایپر",
        "w_sg" to "شاتگان",
        "w_pist" to "کلت",
        "sniper" to "اسنایپر",
        "sniper_sub" to "قفل خودکار اسنایپر روی بدن",
        "sniper_on" to "قفل خودکار اسنایپر",
        "sniper_on_sub" to "وقتی تیر می‌زنی، کراس‌هیر خودکار روی بدن قفل می‌شه",
        "havoc" to "Havoc دو تیر",
        "havoc_sub" to "هر شلیک → دو تیر هم‌زمان (ماکرو)",
        "recoil" to "کاهش recoil",
        "recoil_sub" to "بعد از هر شلیک، counter-swipe به پایین",
        "vision" to "دید",
        "esp" to "ESP",
        "esp_sub" to "اسکلت بدن قرمز از پشت لبه",
        "range" to "برد",
        "r_near" to "نزدیک",
        "r_mid" to "متوسط",
        "r_far" to "دور",
        "dot" to "نشانه قرمز",
        "dot_sub" to "دایره قرمز وسط صفحه به عنوان مرجع حسگر",
        "move" to "حرکت",
        "freeze" to "قفل موقعیت",
        "freeze_sub" to "بازی رو موقتاً متوقف می‌کنه تا ۲.۵ ثانیه",
        "ghost" to "گاست",
        "ghost_sub" to "بدن جا می‌مونه و تو حرکت می‌کنی",
        "fly" to "پرواز عادی",
        "fly_sub" to "نگه‌داشتن دکمه، پرواز در آسمان",
        "fly_car" to "پرواز با ماشین",
        "fly_car_sub" to "سوار ماشین، پرواز روی سر دشمن",
        "jdist" to "مسافت جهش",
        "fly_now" to "جهش",
        "ghost_now" to "گاست فوری",
        "wallet" to "کیف پول",
        "gems" to "HUD جم",
        "gems_sub" to "عدد نمایشی بزرگ. با root، جم واقعی در حافظه",
        "gems_amt" to "تعداد",
        "gem_note" to "فقط نمایشی است. جم واقعی از کد.",
        "gem_write" to "نوشتن جم",
        "gem_write_sub" to "فقط نمایشی. سرور Garena قبول نمی‌کنه",
        "gem_root_needed" to "برای نوشتن جم نیاز به root هست",
        "gem_offset_missing" to "آفست پیدا نشد، Resolve بزن",
        "gem_written" to "جم نوشته شد",
        "gem_high_warn" to "عدد بالا ممکنه مشکوک باشه",
        "coins" to "HUD سکه",
        "coins_sub" to "عدد نمایشی بزرگ. با root، سکه واقعی در حافظه",
        "coin_write" to "نوشتن سکه",
        "coin_write_sub" to "فقط نمایشی. سرور Garena قبول نمی‌کنه",
        "coin_written" to "سکه نوشته شد",
        "coin_root_needed" to "برای نوشتن سکه نیاز به root هست",
        "health" to "سلامت خودکار",
        "health_sub" to "هر تیر ۲۰٪ از سلامت رو برمی‌گردونه تا سقف",
        "health_on" to "فعال‌سازی",
        "health_on_sub" to "هر تیر ۲۰٪ سلامت برمی‌گردونه",
        "codes" to "بانک کد",
        "codes_sub" to "کدهای ردیم رسمی",
        "code_add" to "افزودن",
        "code_hint" to "کد",
        "code_empty" to "کدی نیست",
        "code_go" to "ردیم",
        "redeem" to "صفحه ردیم",
        "redeem_sub" to "سایت رسمی Garena",
        "root" to "روت",
        "root_on" to "فعال‌سازی",
        "root_on_sub" to "درخواست دسترسی su",
        "resolve" to "پیدا کردن آفست",
        "resolve_sub" to "بعد از هر آپدیت",
        "auto_resolve" to "پیدا کردن خودکار",
        "auto_resolve_sub" to "با هر بار باز شدن بازی",
        "speed" to "سرعت",
        "speed_sub" to "ضریب راه رفتن (۱.۰۵ تا ۱.۲۰)",
        "hover" to "هاور",
        "hover_sub" to "ارتفاع کراس‌هیر",
        "net_info" to "اطلاعات شبکه",
        "net_info_sub" to "وضعیت اتصال و اپراتور",
        "carrier" to "اپراتور",
        "wifi_info" to "اطلاعات Wi-Fi",
        "game_scan" to "بررسی فایل بازی",
        "game_scan_sub" to "اندازه کش، OBB، تعداد فایل، دیتا",
        "game_state" to "وضعیت بازی",
        "game_state_sub" to "اجرا و foreground",
        "game_running" to "بازی در حال اجرا",
        "game_foreground" to "بازی در foreground",
        "tool" to "ابزار",
        "calib" to "کالیبراسیون",
        "calib_sub" to "در لابی بزن. ۱۵-۲۰ تا سر",
        "boost" to "بوست",
        "boost_sub" to "پروسه‌های پس‌زمینه رو می‌کشه",
        "reset" to "ریست",
        "reset_sub" to "آفست رو صفر می‌کنه",
        "dock" to "کلیدهای صفحه",
        "dock_sub" to "فقط ۴ دکمه روی داک",
        "st_ready" to "آماده",
        "st_nocap" to "ضبط نیست",
        "st_noacc" to "دسترس‌پذیری خاموش",
        "launching" to "ورود به بازی…",
        "svc_on" to "روشن شد",
        "denied" to "اجازه داده نشد",
        "vpn_on" to "VPN فعال",
        "proxy_on" to "پروکسی فعال",
        "glyph_hs" to "سر",
        "glyph_esp" to "دید",
        "glyph_freeze" to "قفل",
        "glyph_ghost" to "گاست",
        "glyph_fly" to "پرواز",
        "glyph_fly_car" to "ماشین",
        "glyph_gems" to "جم",
        "glyph_coins" to "سکه",
        "glyph_health" to "سلامت",
        "glyph_boost" to "بوست",
        "fps" to "FPS",
        "fps_booster" to "افزایش‌دهنده FPS",
        "fps_booster_sub" to "پروسه‌های پس‌زمینه رو می‌کشه و کش رو پاک می‌کنه",
        "fps_counter" to "نشانگر FPS",
        "fps_counter_sub" to "FPS واقعی از MediaProjection",
        "conn_type" to "نوع اتصال",
        "ip" to "IP",
        "vpn" to "VPN",
        "proxy" to "Proxy",
        "scan_cache" to "کش",
        "scan_obb" to "OBB",
        "scan_files" to "تعداد فایل",
        "scan_data" to "دیتا"
    )

    private val en = mapOf(
        "author" to "Managed by Mohammad Sam Malekzadeh",
        "ver" to "v4.9",
        "master" to "ON / OFF (All)",
        "master_sub" to "Launches game and panel",
        "lang" to "Language",
        "need_ov" to "Overlay required",
        "need_acc" to "Accessibility required",
        "ready" to "Ready",
        "on" to "SAM is live",
        "off" to "Off",
        "close" to "✕",
        "aim" to "Aiming",
        "aim_sub" to "Head lock and shot control",
        "hs" to "Head lock",
        "hs_sub" to "Climbs on red body and holds on head",
        "wasted" to "Wasted ratio",
        "wasted_sub" to "Alternating head, chest",
        "tapfire" to "Tap fire",
        "tapfire_sub" to "Single taps, no bloom. Random 20-60ms delay",
        "smooth" to "Soft aim",
        "smooth_sub" to "Slow short crosshair strokes",
        "crouch" to "Auto crouch",
        "crouch_sub" to "70% after lock, smaller hitbox",
        "weapon" to "Weapon",
        "w_ar" to "AR",
        "w_smg" to "SMG",
        "w_snip" to "Sniper",
        "w_sg" to "Shotgun",
        "w_pist" to "Pistol",
        "sniper" to "Sniper",
        "sniper_sub" to "Sniper auto-lock on body",
        "sniper_on" to "Sniper auto-lock",
        "sniper_on_sub" to "When you shoot, crosshair auto-locks on body",
        "havoc" to "Havoc double",
        "havoc_sub" to "Each trigger → two shots (macro)",
        "recoil" to "Recoil reduction",
        "recoil_sub" to "Counter-swipe down after each shot",
        "vision" to "Vision",
        "esp" to "ESP",
        "esp_sub" to "Red body skeleton past edges",
        "range" to "Range",
        "r_near" to "Near",
        "r_mid" to "Mid",
        "r_far" to "Far",
        "dot" to "Red crosshair",
        "dot_sub" to "Red circle center as sensor reference",
        "move" to "Movement",
        "freeze" to "Freeze",
        "freeze_sub" to "Stops game (kill -STOP) up to 2.5s",
        "ghost" to "Ghost",
        "ghost_sub" to "Body stays, you move",
        "fly" to "Normal fly",
        "fly_sub" to "Hold to fly in sky",
        "fly_car" to "Car fly",
        "fly_car_sub" to "Car fly over nearest enemy",
        "jdist" to "Leap distance",
        "fly_now" to "Leap",
        "ghost_now" to "Ghost now",
        "wallet" to "Wallet",
        "gems" to "Gems HUD",
        "gems_sub" to "Large painted number. With root, real gems in memory",
        "gems_amt" to "Amount",
        "gem_note" to "Display only. Real gems come from codes.",
        "gem_write" to "Write gems",
        "gem_write_sub" to "Display only. Garena server rejects",
        "gem_root_needed" to "Root required for real gems",
        "gem_offset_missing" to "Offset not found, run Resolve",
        "gem_written" to "Gems written",
        "gem_high_warn" to "High value may look suspicious",
        "coins" to "Coins HUD",
        "coins_sub" to "Large painted number. With root, real coins in memory",
        "coin_write" to "Write coins",
        "coin_write_sub" to "Display only. Garena server rejects",
        "coin_written" to "Coins written",
        "coin_root_needed" to "Root required for real coins",
        "health" to "Auto health",
        "health_sub" to "Each shot returns 20% health up to cap",
        "health_on" to "Enable",
        "health_on_sub" to "Each shot returns 20% health",
        "codes" to "Code bank",
        "codes_sub" to "Official redeem codes",
        "code_add" to "Add",
        "code_hint" to "Code",
        "code_empty" to "No code",
        "code_go" to "Redeem",
        "redeem" to "Redeem page",
        "redeem_sub" to "Official Garena site",
        "root" to "Root",
        "root_on" to "Enable",
        "root_on_sub" to "Requests su access",
        "resolve" to "Resolve offsets",
        "resolve_sub" to "After each update",
        "auto_resolve" to "Auto resolve",
        "auto_resolve_sub" to "Every time game opens",
        "speed" to "Speed",
        "speed_sub" to "Walk multiplier (1.05 to 1.20)",
        "hover" to "Hover",
        "hover_sub" to "Crosshair altitude",
        "net_info" to "Network Info",
        "net_info_sub" to "Connection and carrier",
        "carrier" to "Carrier",
        "wifi_info" to "Wi-Fi Info",
        "game_scan" to "Game File Scan",
        "game_scan_sub" to "Cache size, OBB, file count, data",
        "game_state" to "Game State",
        "game_state_sub" to "Running and foreground",
        "game_running" to "Game running",
        "game_foreground" to "Game foreground",
        "tool" to "Tools",
        "calib" to "Calibration",
        "calib_sub" to "In lobby, 15-20 heads",
        "boost" to "Boost",
        "boost_sub" to "Kills background processes",
        "reset" to "Reset",
        "reset_sub" to "Zero offset",
        "dock" to "Screen keys",
        "dock_sub" to "Only 4 keys on dock",
        "st_ready" to "Ready",
        "st_nocap" to "No capture",
        "st_noacc" to "Accessibility off",
        "launching" to "Launching…",
        "svc_on" to "Enabled",
        "denied" to "Denied",
        "vpn_on" to "VPN active",
        "proxy_on" to "Proxy active",
        "glyph_hs" to "H",
        "glyph_esp" to "E",
        "glyph_freeze" to "F",
        "glyph_ghost" to "G",
        "glyph_fly" to "J",
        "glyph_fly_car" to "C",
        "glyph_gems" to "G",
        "glyph_coins" to "C",
        "glyph_health" to "+",
        "glyph_boost" to "B",
        "fps" to "FPS",
        "fps_booster" to "FPS Booster",
        "fps_booster_sub" to "Kills background processes and clears cache",
        "fps_counter" to "FPS Counter",
        "fps_counter_sub" to "Real FPS from MediaProjection",
        "conn_type" to "Connection",
        "ip" to "IP",
        "vpn" to "VPN",
        "proxy" to "Proxy",
        "scan_cache" to "Cache",
        "scan_obb" to "OBB",
        "scan_files" to "Files",
        "scan_data" to "Data"
    )

    fun s(k: String, l: Lang): String =
        (if (l == Lang.FA) fa[k] else en[k]) ?: k
}

class Cfg(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("sam_cfg", Context.MODE_PRIVATE)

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

    var autoResolve: Boolean
        get() = sp.getBoolean("auto_resolve", true)
        set(v) = sp.edit().putBoolean("auto_resolve", v).apply()

    var jumpDist: Int
        get() = sp.getInt("jdist", 110)
        set(v) = sp.edit().putInt("jdist", v.coerceIn(50, 250)).apply()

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

    var pxPerDp: Float
        get() = sp.getFloat("pxdp", 0f)
        set(v) = sp.edit().putFloat("pxdp", v).apply()

    var learned: Float
        get() = sp.getFloat("learn", 0f)
        set(v) = sp.edit().putFloat("learn", v).apply()

    var dot: Boolean
        get() = sp.getBoolean("dot", true)
        set(v) = sp.edit().putBoolean("dot", v).apply()

    var dotSize: Int
        get() = sp.getInt("dot_size", 22)
        set(v) = sp.edit().putInt("dot_size", v.coerceIn(12, 46)).apply()

    var wasted: Int
        get() = sp.getInt("wasted", 50)
        set(v) = sp.edit().putInt("wasted", v.coerceIn(0, 100)).apply()

    var crouch: Boolean
        get() = sp.getBoolean("crouch", true)
        set(v) = sp.edit().putBoolean("crouch", v).apply()

    var tapFire: Boolean
        get() = sp.getBoolean("tapfire", true)
        set(v) = sp.edit().putBoolean("tapfire", v).apply()

    var smooth: Boolean
        get() = sp.getBoolean("smooth", true)
        set(v) = sp.edit().putBoolean("smooth", v).apply()

    var rootOn: Boolean
        get() = sp.getBoolean("root_on", false)
        set(v) = sp.edit().putBoolean("root_on", v).apply()

    var speedOn: Boolean
        get() = sp.getBoolean("speed_on", false)
        set(v) = sp.edit().putBoolean("speed_on", v).apply()

    var speedMul: Int
        get() = sp.getInt("speed_mul", 115)
        set(v) = sp.edit().putInt("speed_mul", v.coerceIn(105, 120)).apply()

    var hoverOn: Boolean
        get() = sp.getBoolean("hover_on", false)
        set(v) = sp.edit().putBoolean("hover_on", v).apply()

    var fpsBooster: Boolean
        get() = sp.getBoolean("fps_booster", false)
        set(v) = sp.edit().putBoolean("fps_booster", v).apply()

    var fpsCounter: Boolean
        get() = sp.getBoolean("fps_counter", false)
        set(v) = sp.edit().putBoolean("fps_counter", v).apply()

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
    private val sp = ctx.applicationContext.getSharedPreferences("sam_codes", Context.MODE_PRIVATE)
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
