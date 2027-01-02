package com.metrowin.keyboard.theme

/** The same three choices, stored separately for settings and the input view. */
enum class BackdropMode(val code: String) {
    NONE("none"), STATIC("static"), ANIMATED("animated");

    fun effective(colors: KeyboardColors, photo: Boolean = false, powerSave: Boolean = false): BackdropMode =
        if (photo || colors.highContrast || colors.background == 0xff000000.toInt()) NONE
        else if (powerSave && this == ANIMATED) STATIC else this

    companion object {
        fun from(value: String?) = entries.firstOrNull { it.code == value } ?: NONE
    }
}
