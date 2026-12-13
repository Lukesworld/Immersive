package io.newmanventures.forma

import org.junit.Assert.*
import org.junit.Test

class ProfilesTest {
    @Test fun pinLimitDoesNotDropOtherPins() {
        val full = Profile("Everyday", listOf("a", "b", "c", "d"))
        assertNull(full.togglePin("e"))
        assertEquals(listOf("a", "c", "d"), full.togglePin("b")?.pins)
    }

    @Test fun applyAndUndoPreserveOriginal() {
        val original = Profile("Focus")
        val history = History(original)
        history.apply(original.copy(dimHome = true))
        history.apply(history.current)
        assertTrue(history.current.dimHome)
        history.undo()
        assertEquals(original, history.current)
        assertFalse(history.canUndo)
    }

    @Test fun searchIgnoresAccentsAndRanksExactFirst() {
        assertEquals("cafe", AppSearch.normalize("  Café "))
        assertEquals(0, AppSearch.rank("cafe", "cafe", "app.coffee"))
        assertEquals(2, AppSearch.rank("fee", "coffee", "app.coffee"))
        assertNull(AppSearch.rank("missing", "coffee", "app.coffee"))
    }
}
