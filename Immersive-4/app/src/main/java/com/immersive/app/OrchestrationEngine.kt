package com.immersive.app

import android.util.Log
import java.lang.reflect.Method

/**
 * Native Go policy is advisory: Android retains a hard safety boundary.
 * The existing Kotlin engine remains available if the optional AAR is absent.
 * A native mismatch disables that bridge for this process.
 */
object OrchestrationEngine {
    const val ACTIVE = 1L
    const val SCREEN_ON = 2L
    const val KEYBOARD = 4L
    const val SYSTEM_WINDOW = 8L
    const val LOCKED = 16L
    const val EXCLUDED = 32L
    const val NOTIFICATION_ENABLED = 64L
    const val POWER_SAVE = 128L
    const val OVERLAY = 1L
    const val PULSE = 2L

    private var method: Method? = null
    private var initialized = false
    private var lastFlags = Long.MIN_VALUE
    private var lastDecision = 0L
    @Volatile var backend = "Not evaluated"
        private set

    fun reference(flags: Long): Long {
        if (flags < 0 || (flags and 255L.inv()) != 0L) return 0L
        if ((flags and 3L) != 3L || (flags and 60L) != 0L) return 0L
        return OVERLAY or (if ((flags and NOTIFICATION_ENABLED) != 0L &&
            (flags and POWER_SAVE) == 0L) PULSE else 0L)
    }

    @Synchronized fun evaluate(flags: Long): Long {
        if (flags == lastFlags) return lastDecision
        val safe = reference(flags)
        if (!initialized) {
            initialized = true
            try {
                method = Class.forName("com.immersive.nativebridge.policy.Policy")
                    .getMethod("evaluate", java.lang.Long.TYPE)
                backend = "Go JNI"
            } catch (e: Exception) {
                backend = "Kotlin fallback"
                Log.i("ImmersivePolicy", "Native policy unavailable", e)
            } catch (e: LinkageError) {
                backend = "Kotlin fallback"
                Log.w("ImmersivePolicy", "Native policy linkage failed", e)
            }
        }
        var result = safe
        val bridge = method
        if (bridge != null) {
            try {
                val native = (bridge.invoke(null, flags) as Number).toLong()
                if (native != safe) {
                    method = null
                    backend = "Kotlin fallback: policy mismatch"
                    Log.e("ImmersivePolicy", "Native policy disagreed with safety policy")
                } else {
                    result = native and safe
                }
            } catch (e: Exception) {
                method = null
                backend = "Kotlin fallback"
                Log.w("ImmersivePolicy", "Native policy call failed", e)
            } catch (e: LinkageError) {
                method = null
                backend = "Kotlin fallback"
                Log.w("ImmersivePolicy", "Native policy linkage failed", e)
            }
        }
        lastFlags = flags
        lastDecision = result
        return result
    }
}
