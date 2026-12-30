package io.github.maxhayim.tvhub.ui

import io.github.maxhayim.tvhub.R
import android.app.AlertDialog
import android.content.Context
import android.view.View
import android.widget.ScrollView
import io.github.maxhayim.tvhub.model.SourceConfig
import io.github.maxhayim.tvhub.model.SourceStatus
import io.github.maxhayim.tvhub.model.SourceType
import io.github.maxhayim.tvhub.ui.Ui.dp

/** Every configured source with its last result, and the way to add, edit, refresh or remove one. */
class SourcesScreen(host: MainActivity) : Screen(host) {
    private val actions = Ui.horizontal(ctx, 16)
    private val list = Ui.vertical(ctx, 10)

    override val view: View = ScrollView(ctx).apply {
        clipChildren = false; clipToPadding = false
        isVerticalScrollBarEnabled = false
        val col = Ui.vertical(ctx, 18)
        col.addView(Ui.text(ctx, ctx.getString(R.string.page_sources), 30f, bold = true))
        col.addView(Ui.text(ctx, ctx.getString(R.string.sources_intro), 16f, Ui.DIM, lines = 2))
        actions.addView(Ui.button(ctx, ctx.getString(R.string.add_source)) { addDialog() })
        actions.addView(Ui.button(ctx, ctx.getString(R.string.refresh_all)) { repo.refreshAll() })
        col.addView(actions)
        col.addView(list)
        addView(col, Ui.lp())
    }

    override fun onShow() {
        watch(repo.sources) { build(it) }
        watch(repo.refresh) { if (!it.running) repo.load() }
    }

    private fun build(sources: List<Pair<SourceConfig, SourceStatus>>) {
        val hadFocus = list.findFocus() != null
        list.removeAllViews()
        if (sources.isEmpty()) list.addView(Ui.text(ctx, ctx.getString(R.string.no_sources), 18f, Ui.DIM))
        sources.forEach { (s, st) ->
            val row = Ui.vertical(ctx, 4).apply {
                isFocusable = true; isClickable = true
                background = Ui.focusable(ctx)
                setPadding(dp(20), dp(14), dp(20), dp(14))
                setOnClickListener { actionsFor(s) }
            }
            row.addView(Ui.text(ctx, if (!s.enabled) ctx.getString(R.string.source_off, s.name) else s.name, 20f, if (s.enabled) Ui.TEXT else Ui.DIM, bold = true))
            row.addView(Ui.text(ctx, typeLabel(ctx, s.type), 14f, Ui.DIM))
            val line = when {
                !s.enabled -> ctx.getString(R.string.turned_off)
                s.type == SourceType.APPS -> ctx.resources.getQuantityString(R.plurals.apps_as_shortcuts, s.packages.size, s.packages.size)
                st.error != null -> st.error
                st.lastRefresh == 0L -> ctx.getString(R.string.not_read)
                s.type == SourceType.XMLTV -> ctx.resources.getQuantityString(R.plurals.guide_channels, st.channelCount, st.channelCount) + " · " + ctx.getString(R.string.read_at, Ui.dayTime(ctx, st.lastRefresh))
                else -> ctx.resources.getQuantityString(R.plurals.channel_count, st.channelCount, st.channelCount) +
                    (if (st.skipped > 0) " · " + ctx.resources.getQuantityString(R.plurals.entries_skipped, st.skipped, st.skipped) else "") +
                    " · " + ctx.getString(R.string.read_at, Ui.dayTime(ctx, st.lastRefresh))
            }
            row.addView(Ui.text(ctx, line, 15f, if (st.error != null && s.enabled) Ui.ERROR else Ui.DIM, lines = 2))
            list.addView(row)
        }
        if (hadFocus) list.getChildAt(0)?.requestFocus()
    }

    private fun actionsFor(s: SourceConfig) {
        val items = arrayOf(
            ctx.getString(if (s.type == SourceType.APPS) R.string.choose_apps else R.string.edit),
            ctx.getString(if (s.enabled) R.string.turn_off else R.string.turn_on),
            ctx.getString(R.string.refresh_all_now),
            ctx.getString(R.string.remove),
        )
        AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(s.name)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> SourceEditorActivity.start(ctx, s.type, s.id)
                    1 -> repo.saveSource(s.copy(enabled = !s.enabled))
                    2 -> repo.refreshAll()
                    3 -> AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle(ctx.getString(R.string.remove_title, s.name))
                        .setMessage(R.string.remove_message)
                        .setPositiveButton(R.string.remove) { _, _ -> repo.deleteSource(s.id) }
                        .setNegativeButton(R.string.cancel, null).show()
                }
            }.show()
    }

    private fun addDialog() {
        val types = SourceType.entries
        AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(R.string.add_source)
            .setItems(types.map { typeLabel(ctx, it) }.toTypedArray()) { _, i -> SourceEditorActivity.start(ctx, types[i], 0) }
            .show()
    }

    override fun focusFirst(): Boolean = actions.getChildAt(0)?.requestFocus() ?: false

    companion object {
        fun typeLabel(c: Context, t: SourceType): String = when (t) {
            SourceType.M3U -> c.getString(R.string.type_m3u)
            SourceType.XMLTV -> c.getString(R.string.type_xmltv)
            SourceType.DISPATCHARR -> "Dispatcharr"
            SourceType.HDHOMERUN -> c.getString(R.string.type_hdhomerun)
            SourceType.APPS -> c.getString(R.string.type_apps)
        }
    }
}
