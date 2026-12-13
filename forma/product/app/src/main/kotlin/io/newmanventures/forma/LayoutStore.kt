package io.newmanventures.forma

import android.content.SharedPreferences

internal enum class Layout(val title: String) {
    Everyday("Everyday"), Focus("Focus");
}

internal data class HomeControls(val dim: Boolean = false, val awake: Boolean = false) {
    fun encoded(): String = ((if (dim) 1 else 0) or (if (awake) 2 else 0)).toString()

    companion object {
        fun decode(raw: String?): HomeControls? {
            val flags = raw?.toIntOrNull()?.takeIf { it in 0..3 } ?: return null
            return HomeControls(dim = flags and 1 != 0, awake = flags and 2 != 0)
        }
    }
}

internal interface LayoutStorage {
    fun get(key: String): String?
    fun write(changes: Map<String, String?>)
}

internal class AndroidLayoutStorage(private val preferences: SharedPreferences) : LayoutStorage {
    override fun get(key: String) = preferences.getString(key, null)
    override fun write(changes: Map<String, String?>) {
        preferences.edit().apply {
            changes.forEach { (key, value) -> if (value == null) remove(key) else putString(key, value) }
        }.apply()
    }
}

internal class LayoutStore(private val storage: LayoutStorage) {
    fun active() = Layout.entries.firstOrNull { it.name == storage.get("active") } ?: Layout.Everyday

    fun choose(layout: Layout) = storage.write(mapOf("active" to layout.name))

    fun profile(layout: Layout): Profile {
        val pins = storage.get(layout.key("pins")).orEmpty().lineSequence()
            .filter { it.isNotBlank() && it.length <= 512 && '/' in it }.distinct().take(4).toList()
        val controls = controls(layout)
        return Profile(layout.title, pins, controls.dim, controls.awake)
    }

    fun togglePin(layout: Layout, component: String): Boolean {
        if (component.isBlank() || '/' !in component || component.length > 512 ||
            component.any { it.isWhitespace() }) return false
        val updated = profile(layout).togglePin(component) ?: return false
        storage.write(mapOf(layout.key("pins") to updated.pins.joinToString("\n")))
        return true
    }

    fun controls(layout: Layout) = HomeControls.decode(storage.get(layout.key("current"))) ?: HomeControls()

    fun previous(layout: Layout) = HomeControls.decode(storage.get(layout.key("previous")))

    fun apply(layout: Layout, next: HomeControls) {
        val before = controls(layout)
        if (before == next) return
        storage.write(mapOf(layout.key("current") to next.encoded(), layout.key("previous") to before.encoded()))
    }

    fun undo(layout: Layout): Boolean {
        val saved = previous(layout) ?: return false
        storage.write(mapOf(layout.key("current") to saved.encoded(), layout.key("previous") to null))
        return true
    }

    private fun Layout.key(suffix: String) = "profile.v1.$name.$suffix"
}
