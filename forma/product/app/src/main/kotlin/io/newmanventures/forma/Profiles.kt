package io.newmanventures.forma

import java.text.Normalizer
import java.util.Locale

internal data class Profile(
    val title: String,
    val pins: List<String> = emptyList(),
    val dimHome: Boolean = false,
    val stayAwake: Boolean = false,
) {
    fun togglePin(key: String): Profile? = when {
        key in pins -> copy(pins = pins.filterNot { it == key })
        pins.size >= 4 -> null
        else -> copy(pins = pins + key)
    }
}

internal class History<T>(initial: T) {
    var current: T = initial
        private set
    private var previous: T? = null
    val canUndo get() = previous != null
    fun apply(next: T) {
        if (next != current) {
            previous = current
            current = next
        }
    }
    fun undo() {
        previous?.let { current = it }
        previous = null
    }
}

internal object AppSearch {
    private val accents = Regex("\\p{M}+")
    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(accents, "").trim().lowercase(Locale.ROOT)

    fun rank(query: String, label: String, packageName: String) = when {
        query.isEmpty() || query == label -> 0
        label.startsWith(query) -> 1
        query in label -> 2
        query in packageName -> 3
        else -> null
    }
}
