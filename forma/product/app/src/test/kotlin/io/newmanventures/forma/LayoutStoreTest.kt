package io.newmanventures.forma

import org.junit.Assert.*
import org.junit.Test

class LayoutStoreTest {
    private class Memory : LayoutStorage {
        val entries = mutableMapOf<String, String>()
        override fun get(key: String) = entries[key]
        override fun write(changes: Map<String, String?>) {
            changes.forEach { (k, v) -> if (v == null) entries.remove(k) else entries[k] = v }
        }
    }

    @Test fun activeLayoutPinsAndControlsSurviveStoreRecreation() {
        val disk = Memory()
        val store = LayoutStore(disk)
        store.choose(Layout.Focus)
        assertTrue(store.togglePin(Layout.Focus, "app.mail/.Main"))
        store.apply(Layout.Focus, HomeControls(dim = true))
        val restored = LayoutStore(disk)
        assertEquals(Layout.Focus, restored.active())
        assertEquals(listOf("app.mail/.Main"), restored.profile(Layout.Focus).pins)
        assertTrue(restored.controls(Layout.Focus).dim)
        assertEquals(HomeControls(), restored.controls(Layout.Everyday))
        assertTrue(restored.profile(Layout.Everyday).pins.isEmpty())
    }

    @Test fun undoRestoresOnlyControlsOfSelectedLayout() {
        val store = LayoutStore(Memory())
        store.apply(Layout.Everyday, HomeControls(awake = true))
        store.togglePin(Layout.Everyday, "app.music/.Player")
        store.apply(Layout.Focus, HomeControls(dim = true, awake = true))
        assertTrue(store.undo(Layout.Everyday))
        assertFalse(store.undo(Layout.Everyday))
        assertEquals(HomeControls(), store.controls(Layout.Everyday))
        assertEquals(HomeControls(dim = true, awake = true), store.controls(Layout.Focus))
        assertEquals(listOf("app.music/.Player"), store.profile(Layout.Everyday).pins)
    }

    @Test fun malformedStorageAndPinsAreBounded() {
        val disk = Memory()
        disk.entries["active"] = "Typo"
        disk.entries["profile.v1.Focus.current"] = "99"
        disk.entries["profile.v1.Focus.pins"] = "wrong\na/.X\na/.X\nb/.X\nc/.X\nd/.X\ne/.X"
        val store = LayoutStore(disk)
        assertEquals(Layout.Everyday, store.active())
        assertEquals(HomeControls(), store.controls(Layout.Focus))
        assertEquals(listOf("a/.X","b/.X","c/.X","d/.X"), store.profile(Layout.Focus).pins)
        assertFalse(store.togglePin(Layout.Focus, "f/.X"))
        assertFalse(store.togglePin(Layout.Focus, "f/.X\ng/.X"))
    }

    @Test fun noOpDoesNotOverwriteUndo() {
        val store = LayoutStore(Memory())
        store.apply(Layout.Focus, HomeControls(dim = true))
        store.apply(Layout.Focus, HomeControls(dim = true))
        assertEquals(HomeControls(), store.previous(Layout.Focus))
    }
}
