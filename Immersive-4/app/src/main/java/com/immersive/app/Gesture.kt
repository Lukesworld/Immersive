package com.immersive.app

import kotlin.math.abs
import kotlin.math.max

enum class Edge { LEFT, RIGHT, TOP, BOTTOM }
enum class Gesture { TAP, HOLD, INWARD, ALONG_POSITIVE, ALONG_NEGATIVE }
enum class Action { NONE, BACK, HOME, RECENTS, NOTIFICATIONS, QUICK_SETTINGS, LOCK, SCREENSHOT, VOLUME, BRIGHTNESS, CAMERA, APP, SETTINGS }
data class Zone(val edge: Edge, val index: Int) { val key get() = "${edge.name}_$index" }
data class GestureConfig(val distance: Float = 28f, val slop: Float = 8f, val holdMs: Long = 350L, val adaptive: Boolean = true)
object Recognizer {
    fun classify(edge: Edge, dx: Float, dy: Float, ms: Long, c: GestureConfig): Gesture? {
        val inward = when(edge) { Edge.LEFT -> dx; Edge.RIGHT -> -dx; Edge.TOP -> dy; Edge.BOTTOM -> -dy }
        val along = if(edge == Edge.LEFT || edge == Edge.RIGHT) dy else dx
        val motion = max(abs(dx),abs(dy))
        val threshold = if(c.adaptive && ms in 1..180 && motion / ms >= 0.18f) max(c.slop * 1.8f, c.distance * 0.78f) else c.distance
        if (inward >= threshold && inward >= abs(along)*0.8f) return Gesture.INWARD
        if (abs(along) >= threshold && abs(along) > abs(inward)*1.2f) return if(along > 0) Gesture.ALONG_POSITIVE else Gesture.ALONG_NEGATIVE
        if (motion <= c.slop) return if(ms >= c.holdMs) Gesture.HOLD else Gesture.TAP
        return null
    }
}
class SliderSteps(private val step: Float) {
    private var residual = 0f
    fun feed(delta: Float): Int { residual += delta; val n = (residual / step).toInt(); residual -= n*step; return n }
}
