package net.you.torchdimmer

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Info screen: what this phone's flashlight supports, plus buttons to drop the widgets on the home screen. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val t = Torch(this)
        val support = when {
            t.cameraId == null -> "This device has no flashlight."
            t.maxLevel <= 1 -> "This phone's flashlight is on/off only (no brightness levels exposed to apps)."
            else -> "Flashlight brightness: ${t.maxLevel} hardware levels (default ${t.defaultLevel}).\n" +
                "Widget steps use levels ${t.levels.joinToString(", ")}."
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        root.addView(TextView(this).apply {
            textSize = 17f
            text = """
                |Torch Dimmer
                |
                |$support
                |
                |1x1: tap = on at the dimmest step. Each quick tap (within ${Steps.TAP_WINDOW_MS / 1000} s of the last) = one step brighter. Tap at full brightness, or after a pause, = off. The dots show the step.
                |
                |4x1: OFF plus one button per brightness step (percent of full). The lit button is the current one.
                |
                |Add them with the buttons below, or long-press the home screen > Widgets > Torch Dimmer.
                |""".trimMargin()
        })
        root.addView(pinButton("Add 1x1 tap widget", TapWidget::class.java))
        root.addView(pinButton("Add 4x1 buttons widget", BarWidget::class.java))
        setContentView(android.widget.ScrollView(this).apply { fitsSystemWindows = true; addView(root) })
    }

    private fun pinButton(label: String, cls: Class<*>) = Button(this).apply {
        text = label
        setOnClickListener {
            val mgr = getSystemService(AppWidgetManager::class.java)
            if (!mgr.isRequestPinAppWidgetSupported ||
                !mgr.requestPinAppWidget(ComponentName(this@MainActivity, cls), null, null)) {
                Toast.makeText(this@MainActivity,
                    "This launcher can't add widgets from an app; use the widget picker.", Toast.LENGTH_LONG).show()
            }
        }
    }
}
