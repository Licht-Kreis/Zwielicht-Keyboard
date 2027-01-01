package com.metrowin.keyboard.engine

/** Pure decisions on the bounded text immediately before the cursor. */
internal object TypingContext {
    private const val CLOSERS = "\"'”’»)]}"
    private const val OPENERS = "\"'“‘«([{¿¡"
    private val titles = setOf("mr", "mrs", "ms", "dr", "prof", "sr", "sra", "srta", "lic", "ing", "dra", "ud", "uds")

    fun sentenceShift(before: CharSequence?, marks: String, editor: Boolean): Boolean {
        if (before.isNullOrEmpty()) return editor
        var i = before.lastIndex
        while (i >= 0 && before[i] in OPENERS) {
            if (before[i] == '¿' || before[i] == '¡') return true
            i--
        }
        if (i < 0 || !before[i].isWhitespace()) return editor
        while (i >= 0 && before[i].isWhitespace()) {
            if (before[i] == '\n' || before[i] == '\r') return true
            i--
        }
        while (i >= 0 && before[i] in CLOSERS) i--
        if (i < 0) return editor
        val mark = before[i]
        if (mark == '.') {
            val token = before.subSequence(0, i).takeLastWhile { it.isLetter() || it == '.' }.toString()
            if (token.lowercase() in titles || token.length == 1 && token[0].isUpperCase() ||
                token.length >= 3 && token[token.lastIndex-1] == '.' && token.last().isLetter()) return false
        }
        return editor || mark in marks
    }

    fun protectedPrefix(before: CharSequence?): Boolean {
        if (before == null) return false
        for (i in before.indices.reversed()) {
            val c = before[i]
            if (c.isWhitespace()) break
            if (c in "@#_/" || c.isDigit()) return true
            if (c == '.' && i > 0 && before[i-1].isLetterOrDigit()) return true
        }
        return false
    }

    fun intentionalCase(word: String): Boolean {
        if (word.length < 2) return false
        if (word.all { it.isUpperCase() }) return word.length <= 3
        return (1 until word.length).any { word[it].isUpperCase() }
    }
}
