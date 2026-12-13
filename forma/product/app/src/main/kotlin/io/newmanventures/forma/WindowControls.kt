package io.newmanventures.forma

import android.app.role.RoleManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.view.Window
import android.view.WindowManager

internal object WindowControls {
    fun apply(window: Window, dim: Boolean, awake: Boolean) {
        window.attributes = window.attributes.apply { screenBrightness = if (dim) .30f else -1f }
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (awake) window.addFlags(flag) else window.clearFlags(flag)
    }

    fun description(context: Context): CharSequence {
        val saver = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode ?: false
        val home = if (Build.VERSION.SDK_INT < 29) {
            "Choose or inspect in Android settings"
        } else {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm?.isRoleHeld(RoleManager.ROLE_HOME) == true) "Forma" else "Another app or not selected"
        }
        return "Default Home: $home\nBattery Saver: ${if (saver) "on" else "off"}\n" +
            "Profile brightness and timeout changes apply only while Forma is visible."
    }
}
