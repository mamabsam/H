package ir.sam.panel

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat

class Panel(private val ctx: Context, private val cfg: Cfg, private val actions: Actions) {

    interface Actions {
        fun flyNow()
        fun ghostNow()
        fun calibrate()
        fun boost()
        fun close()
        fun onRefreshEsp()
        fun onRefreshFps()
        fun onDockRefresh()
    }

    private lateinit var body: LinearLayout

    fun build(): View {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(ctx, 12f), Ui.dp(ctx, 10f), Ui.dp(ctx, 12f), Ui.dp(ctx, 12f))
            setBackgroundDrawable(Ui.round(ctx, 18f, "#F20B0F14", "#33FFFFFF"))
        }
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(Ui.label(ctx, "SAM 5.12.3v", 18f, "#FFFFFF", true),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(TextView(ctx).apply {
            text = "✕"
            setTextColor(Color.parseColor(Ui.PINK))
            textSize = 18f
            gravity = Gravity.CENTER
            setOnClickListener { actions.close() }
        }, LinearLayout.LayoutParams(Ui.dp(ctx, 26f), Ui.dp(ctx, 26f)))
        card.addView(head)
        card.addView(Ui.divider(ctx))

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 420f)
            )
        }
        body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)
        card.addView(scroll)
        rebuild()
        return card
    }

    private fun rebuild() {
        body.removeAllViews()
        body.layoutDirection = View.LAYOUT_DIRECTION_RTL

        // Language
        val langRow = Ui.row(ctx)
        langRow.addView(Ui.label(ctx, "زبان", 10f, Ui.GREY))
        langRow.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        langRow.addView(chip("فارسی", cfg.lang == Lang.FA) { cfg.lang = Lang.FA; rebuild() })
        langRow.addView(chip("EN", cfg.lang == Lang.EN) { cfg.lang = Lang.EN; rebuild() })
        body.addView(langRow)

        // Aim
        section("هدف‌گیری")
        toggle("قفل سر", cfg.hs) { cfg.hs = it }
        toggle("تیر تک", cfg.tapFire) { cfg.tapFire = it }
        toggle("تیر نرم", cfg.smooth) { cfg.smooth = it }
        toggle("کراچ خودکار", cfg.crouch) { cfg.crouch = it }

        divider()
        // Sniper
        section("اسنایپر")
        toggle("قفل خودکار اسنایپر", cfg.sniperOn) { cfg.sniperOn = it }
        toggle("Havoc دو تیر", cfg.havocOn) { cfg.havocOn = it }
        toggle("کاهش recoil", cfg.recoilOn) { cfg.recoilOn = it }

        divider()
        // Vision
        section("دید")
        toggle("ESP", cfg.esp) { cfg.esp = it; actions.onRefreshEsp() }
        toggle("نشانه قرمز", cfg.dot) { cfg.dot = it }

        divider()
        // Move
        section("حرکت")
        toggle("قفل موقعیت", cfg.freeze) { cfg.freeze = it; actions.onDockRefresh() }
        toggle("گاست", cfg.ghost) { cfg.ghost = it; actions.onDockRefresh() }
        toggle("پرواز عادی", cfg.flyNormal) { cfg.flyNormal = it; actions.onDockRefresh() }
        toggle("پرواز با ماشین", cfg.flyCar) { cfg.flyCar = it; actions.onDockRefresh() }

        divider()
        // Wallet
        section("کیف پول")
        toggle("HUD جم", cfg.gemsOn) { cfg.gemsOn = it }
        toggle("HUD سکه", cfg.coinsOn) { cfg.coinsOn = it }

        divider()
        // Health
        section("سلامت")
        toggle("سلامت خودکار", cfg.healthOn) { cfg.healthOn = it }

        divider()
        // FPS
        section("FPS")
        toggle("افزایش‌دهنده FPS", cfg.fpsBooster) { cfg.fpsBooster = it }
        toggle("نشانگر FPS", cfg.fpsCounter) { cfg.fpsCounter = it; actions.onRefreshFps() }

        divider()
        // Actions
        section("ابزار")
        action("جهش", Ui.VIOLET) { actions.flyNow() }
        action("گاست فوری", Ui.BLUE) { actions.ghostNow() }
        action("کالیبراسیون", Ui.BLUE) { actions.calibrate() }
        action("بوست", Ui.GREEN) { actions.boost() }
    }

    private fun section(t: String) {
        body.addView(Ui.label(ctx, t, 11f, Ui.PINK, true).apply {
            setPadding(0, Ui.dp(ctx, 8f), 0, Ui.dp(ctx, 4f))
        })
    }

    private fun divider() {
        body.addView(Ui.divider(ctx))
    }

    private fun toggle(t: String, v: Boolean, cb: (Boolean) -> Unit) {
        val r = Ui.row(ctx)
        r.setPadding(0, Ui.dp(ctx, 4f), 0, Ui.dp(ctx, 4f))
        r.addView(Ui.label(ctx, t, 12f, "#FFFFFF"),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        r.addView(SwitchCompat(ctx).apply {
            isChecked = v
            setOnCheckedChangeListener { _, b -> cb(b); rebuild() }
        })
        body.addView(r)
    }

    private fun chip(t: String, active: Boolean, tap: () -> Unit): TextView =
        Ui.label(ctx, t, 10f, "#FFFFFF").apply {
            gravity = Gravity.CENTER
            setPadding(Ui.dp(ctx, 9f), Ui.dp(ctx, 5f), Ui.dp(ctx, 9f), Ui.dp(ctx, 5f))
            setBackgroundDrawable(Ui.round(ctx, 9f, if (active) Ui.BLUE else Ui.CARD))
            setOnClickListener { tap() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = Ui.dp(ctx, 5f) }
        }

    private fun action(k: String, hex: String, tap: () -> Unit): View =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(ctx, 10f), Ui.dp(ctx, 7f), Ui.dp(ctx, 10f), Ui.dp(ctx, 7f))
            setBackgroundDrawable(Ui.round(ctx, 11f, hex, if (hex == Ui.CARD) Ui.LINE else null))
            addView(Ui.label(ctx, k, 12f, "#FFFFFF", true))
            setOnClickListener { tap() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Ui.dp(ctx, 6f) }
        }
}
