package com.metrowin.keyboard.ui

/** Selection intent comes from touch. Only the editor can confirm a range or a cursor move. */
internal class CompassSelection {
    var selecting = false
        private set
    private var start = -1
    private var end = -1
    val length get() = if (start < 0 || end < 0) null else kotlin.math.abs(end - start)
    var label = ""
        private set

    fun reset() {
        selecting = false
        start = -1
        end = -1
        label = ""
    }

    fun mode(on: Boolean) {
        selecting = on
        updateLabel()
    }

    fun matches(a: Int, b: Int) = a == start && b == end

    fun report(a: Int, b: Int): Boolean {
        if (matches(a, b)) return false
        val moved = start >= 0 && end >= 0 && a >= 0 && b >= 0 && (a != start || b != end)
        start = a
        end = b
        updateLabel()
        return moved
    }

    private fun updateLabel() {
        val n = length
        label = when {
            !selecting -> ""
            n == null -> "SEL"
            n > 9999 -> "SEL 9999+"
            else -> "SEL $n"
        }
    }
}
