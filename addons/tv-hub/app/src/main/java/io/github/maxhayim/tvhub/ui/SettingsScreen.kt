package io.github.maxhayim.tvhub.ui

import io.github.maxhayim.tvhub.R
import android.app.AlertDialog
import android.content.Intent
import android.view.View
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import io.github.maxhayim.tvhub.BuildConfig
import io.github.maxhayim.tvhub.ui.Ui.dp

class SettingsScreen(host: MainActivity) : Screen(host) {
    private val list = Ui.vertical(ctx, 8)

    override val view: View = ScrollView(ctx).apply {
        clipChildren = false; clipToPadding = false
        isVerticalScrollBarEnabled = false
        val col = Ui.vertical(ctx, 18)
        col.addView(Ui.text(ctx, ctx.getString(R.string.page_settings), 30f, bold = true))
        col.addView(list)
        addView(col, Ui.lp())
        build()
    }

    private fun build() {
        val p = repo.prefs
        list.removeAllViews()
        row(ctx.getString(R.string.merge_title), ctx.getString(if (p.mergeDuplicates) R.string.merge_on else R.string.merge_off)) {
            repo.setMerge(!p.mergeDuplicates); build()
        }
        row(ctx.getString(R.string.guide_length), ctx.resources.getQuantityString(R.plurals.guide_days, p.guideDays, p.guideDays)) {
            p.guideDays = when (p.guideDays) { 1 -> 2; 2 -> 3; 3 -> 7; else -> 1 }; build()
            Toast.makeText(ctx, R.string.next_refresh, Toast.LENGTH_SHORT).show()
        }
        row(ctx.getString(R.string.refresh_on_open), if (p.refreshHours == 0) ctx.getString(R.string.refresh_never) else ctx.getString(R.string.refresh_older, p.refreshHours)) {
            p.refreshHours = when (p.refreshHours) { 6 -> 12; 12 -> 24; 24 -> 0; else -> 6 }; build()
        }
        row(ctx.getString(R.string.autoplay_title),
            ctx.getString(if (p.autoPlay) R.string.autoplay_on else R.string.autoplay_off)) {
            p.autoPlay = !p.autoPlay; build()
        }
        row(ctx.getString(R.string.animations), ctx.getString(if (p.animations) R.string.on else R.string.animations_off)) {
            p.animations = !p.animations; build()
        }
        row(ctx.getString(R.string.clear_recents), ctx.getString(R.string.clear_recents_sub)) {
            repo.clearRecents(); Toast.makeText(ctx, R.string.cleared, Toast.LENGTH_SHORT).show()
        }
        row(ctx.getString(R.string.setup_again), ctx.getString(R.string.setup_again_sub)) {
            ctx.startActivity(Intent(ctx, OnboardingActivity::class.java))
        }
        row(ctx.getString(R.string.about), ctx.getString(R.string.about_sub, BuildConfig.VERSION_NAME)) { about() }
    }

    private fun row(title: String, sub: String, onClick: () -> Unit) {
        val r = Ui.vertical(ctx, 4).apply {
            isFocusable = true; isClickable = true
            background = Ui.focusable(ctx)
            setPadding(dp(20), dp(14), dp(20), dp(14))
            setOnClickListener {
                val idx = list.indexOfChild(this)
                onClick()
                list.getChildAt(idx)?.requestFocus()
            }
        }
        r.addView(Ui.text(ctx, title, 20f, bold = true))
        r.addView(Ui.text(ctx, sub, 15f, Ui.DIM, lines = 2))
        list.addView(r)
    }

    private fun about() {
        val text = ctx.assets.open("licenses.txt").bufferedReader().use { it.readText() }
        AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("TV Hub ${BuildConfig.VERSION_NAME}")
            .setView(ScrollView(ctx).apply {
                isFocusable = true
                addView(TextView(ctx).apply { this.text = text; setTextColor(Ui.TEXT); textSize = 14f; setPadding(dp(28), dp(8), dp(28), dp(8)) })
            })
            .setPositiveButton(R.string.close, null).show()
    }

    override fun focusFirst(): Boolean = list.getChildAt(0)?.requestFocus() ?: false
}
