package net.you.torchdimmer

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews

private const val ACTION_TAP = "net.you.torchdimmer.TAP"
private const val ACTION_SET = "net.you.torchdimmer.SET"
private const val EXTRA_STEP = "step" // -1 = off

private const val PREFS = "torch"
private const val KEY_LAST_TAP = "lastTapElapsed"

private const val COLOR_OFF = 0xFF2B2B2B.toInt()
private const val COLOR_ON = 0xFFFFC13B.toInt()
private const val COLOR_ICON_OFF = 0xFF9E9E9E.toInt()
private const val COLOR_ICON_ON = 0xFF2B2B2B.toInt()

private val BAR_BUTTONS = intArrayOf(R.id.b0, R.id.b1, R.id.b2, R.id.b3, R.id.b4, R.id.b5, R.id.b6)

/** Shared handling for both widgets: run the action off the main thread, then redraw everything. */
abstract class TorchWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        background { val t = Torch(context); refreshAll(context, t, t.state()) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ACTION_TAP && action != ACTION_SET) return super.onReceive(context, intent)
        val pending = goAsync()
        Thread {
            try {
                val t = Torch(context)
                val now = t.state()
                val step = if (action == ACTION_TAP) {
                    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    val nowMs = SystemClock.elapsedRealtime()
                    val since = nowMs - prefs.getLong(KEY_LAST_TAP, 0L)
                    prefs.edit().putLong(KEY_LAST_TAP, nowMs).apply()
                    Steps.nextOnTap(now.on, Steps.stepFor(now.level, t.levels), t.levels.size, since)
                } else intent.getIntExtra(EXTRA_STEP, -1)
                val level = if (step < 0) 0 else t.levels[step.coerceAtMost(t.levels.size - 1)]
                val ok = t.set(level)
                refreshAll(context, t, if (ok) Torch.State(level > 0, level) else t.state())
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun background(block: () -> Unit) {
        val pending = goAsync()
        Thread { try { block() } finally { pending.finish() } }.start()
    }
}

class TapWidget : TorchWidget()
class BarWidget : TorchWidget()

private fun broadcast(context: Context, cls: Class<*>, action: String, step: Int, req: Int): PendingIntent {
    val i = Intent(context, cls).setAction(action).putExtra(EXTRA_STEP, step)
    return PendingIntent.getBroadcast(context, req, i,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

fun refreshAll(context: Context, t: Torch, s: Torch.State) {
    val mgr = AppWidgetManager.getInstance(context)
    val step = if (s.on) Steps.stepFor(s.level, t.levels) else -1
    val n = t.levels.size

    val tapIds = mgr.getAppWidgetIds(ComponentName(context, TapWidget::class.java))
    if (tapIds.isNotEmpty()) {
        val v = RemoteViews(context.packageName, R.layout.widget_tap)
        // Background brightens with the step so the tile itself shows how bright it is.
        val alpha = if (step < 0) 255 else 110 + 145 * (step + 1) / n
        v.setInt(R.id.bg, "setColorFilter", if (step < 0) COLOR_OFF else COLOR_ON)
        v.setInt(R.id.bg, "setImageAlpha", alpha)
        v.setInt(R.id.icon, "setColorFilter", if (step < 0) COLOR_ICON_OFF else COLOR_ICON_ON)
        v.setImageViewResource(R.id.icon, if (step < 0) R.drawable.ic_flashlight_off else R.drawable.ic_flashlight_on)
        if (n > 1) {
            v.setViewVisibility(R.id.dots, View.VISIBLE)
            v.setTextViewText(R.id.dots, (0 until n).joinToString("") { if (it <= step) "●" else "○" })
            v.setTextColor(R.id.dots, if (step < 0) COLOR_ICON_OFF else COLOR_ICON_ON)
        } else v.setViewVisibility(R.id.dots, View.GONE)
        v.setOnClickPendingIntent(R.id.root, broadcast(context, TapWidget::class.java, ACTION_TAP, 0, 0))
        mgr.updateAppWidget(tapIds, v)
    }

    val barIds = mgr.getAppWidgetIds(ComponentName(context, BarWidget::class.java))
    if (barIds.isNotEmpty()) {
        val v = RemoteViews(context.packageName, R.layout.widget_bar)
        BAR_BUTTONS.forEachIndexed { i, id ->
            val bStep = i - 1 // button 0 is Off
            if (bStep >= n) { v.setViewVisibility(id, View.GONE); return@forEachIndexed }
            v.setViewVisibility(id, View.VISIBLE)
            val label = when {
                bStep < 0 -> "OFF"
                t.maxLevel <= 1 -> "ON"
                else -> "${(t.levels[bStep] * 100 / t.maxLevel).coerceAtLeast(1)}%"
            }
            v.setTextViewText(id, label)
            val active = bStep == step
            v.setInt(id, "setBackgroundResource", if (active) R.drawable.btn_active else R.drawable.btn_idle)
            v.setTextColor(id, if (active) COLOR_ICON_ON else 0xFFE0E0E0.toInt())
            v.setOnClickPendingIntent(id, broadcast(context, BarWidget::class.java, ACTION_SET, bStep, 100 + i))
        }
        mgr.updateAppWidget(barIds, v)
    }
}
