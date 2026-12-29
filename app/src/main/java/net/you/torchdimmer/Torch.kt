package net.you.torchdimmer

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** The rear flashlight: find it, read its state, set a strength level. No permission needed. */
class Torch(context: Context) {
    private val cm = context.getSystemService(CameraManager::class.java)

    /** First camera with a flash unit (the rear one on every phone that has a torch). */
    val cameraId: String? = cm.cameraIdList.firstOrNull { id ->
        cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    }

    /** Highest strength level; 1 = on/off only (Android < 13 or no dimmable LED). 0 = no torch. */
    val maxLevel: Int = when {
        cameraId == null -> 0
        Build.VERSION.SDK_INT >= 33 ->
            cm.getCameraCharacteristics(cameraId)
                .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
        else -> 1
    }

    /** Level Android uses when the torch is switched on the ordinary way (quick settings). */
    val defaultLevel: Int = if (cameraId != null && Build.VERSION.SDK_INT >= 33) {
        cm.getCameraCharacteristics(cameraId)
            .get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL) ?: 1
    } else 1

    val levels: List<Int> = Steps.levels(maxLevel)

    data class State(val on: Boolean, val level: Int)

    /**
     * Ask the system whether the torch is on right now. There is no direct getter: registering a
     * TorchCallback fires it immediately with the current mode, so wait briefly for that.
     */
    fun state(): State {
        val id = cameraId ?: return State(false, 0)
        val thread = HandlerThread("torch-state").apply { start() }
        var on = false
        val latch = CountDownLatch(1)
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(camId: String, enabled: Boolean) {
                if (camId == id) { on = enabled; latch.countDown() }
            }
            override fun onTorchModeUnavailable(camId: String) {
                if (camId == id) { on = false; latch.countDown() }
            }
        }
        cm.registerTorchCallback(cb, Handler(thread.looper))
        val got = latch.await(500, TimeUnit.MILLISECONDS)
        if (!got) Log.w(TAG, "torch state: no callback within 500 ms")
        cm.unregisterTorchCallback(cb)
        thread.quitSafely()
        val level = if (on && Build.VERSION.SDK_INT >= 33) {
            runCatching { cm.getTorchStrengthLevel(id) }.getOrDefault(defaultLevel)
        } else if (on) 1 else 0
        return State(on, level)
    }

    /** level <= 0 turns it off. Returns false if the camera refused (in use by a camera app). */
    fun set(level: Int): Boolean {
        val id = cameraId ?: return false
        return try {
            when {
                level <= 0 -> cm.setTorchMode(id, false)
                Build.VERSION.SDK_INT >= 33 && maxLevel > 1 ->
                    run {
                        val l = level.coerceIn(1, maxLevel)
                        // The API says this also turns an off torch on. Some HALs (the emulator's)
                        // only change the level, so if it is still off, switch it on and set it again.
                        // Not setTorchMode first: that would flash the default (bright) level.
                        cm.turnOnTorchWithStrengthLevel(id, l)
                        if (!state().on) {
                            cm.setTorchMode(id, true)
                            cm.turnOnTorchWithStrengthLevel(id, l)
                        }
                    }
                else -> cm.setTorchMode(id, true)
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "torch set($level) failed", e)
            false
        }
    }

    companion object { const val TAG = "TorchDimmer" }
}
