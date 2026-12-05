package com.immersive.app

import android.content.Context
import android.graphics.Color

class Prefs(context: Context) {
    val data = context.getSharedPreferences("immersive_v4", Context.MODE_PRIVATE)
    fun bool(k: String, d: Boolean = false) = data.getBoolean(k,d)
    fun int(k: String,d:Int) = data.getInt(k,d)
    fun str(k: String,d:String="") = data.getString(k,d) ?: d
    fun set(k:String,v:Boolean) { data.edit().putBoolean(k,v).apply() }
    fun set(k:String,v:Int) { data.edit().putInt(k,v).apply() }
    fun set(k:String,v:String) { data.edit().putString(k,v).apply() }
    val active get() = bool("consent") && bool("enabled")
    val count get() = int("segments",3).coerceIn(1,8)
    val color get() = int("color",Color.rgb(101,229,199))
    fun zoneEnabled(z:Zone) = bool("zone_${z.key}", z.edge == Edge.LEFT || z.edge == Edge.RIGHT)
    fun action(z:Zone,g:Gesture):Action {
        val fallback = if(g == Gesture.INWARD) when(z.edge) { Edge.LEFT -> Action.BACK; Edge.RIGHT -> Action.VOLUME; Edge.TOP -> Action.NOTIFICATIONS; Edge.BOTTOM -> Action.HOME } else Action.NONE
        return runCatching { Action.valueOf(str("action_${z.key}_${g.name}",fallback.name)) }.getOrDefault(fallback)
    }
}
