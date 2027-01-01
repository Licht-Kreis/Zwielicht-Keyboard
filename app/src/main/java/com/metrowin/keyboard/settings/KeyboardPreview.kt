package com.metrowin.keyboard.settings

import android.content.Context
import android.util.AttributeSet
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.metrowin.keyboard.KeyboardApp
import com.metrowin.keyboard.R
import com.metrowin.keyboard.layout.KeyboardBuilder
import com.metrowin.keyboard.theme.KeyboardTheme
import com.metrowin.keyboard.ui.KeyboardView
import com.metrowin.keyboard.ui.Slot
import com.metrowin.keyboard.ui.SuggestionBar

/**
 * A live picture of the keyboard in the settings, drawn by the same views the keyboard uses, so what is changed on this screen
 * (height, width, position, spacing, number row, globe key, look) is seen at once. Not touchable: the button below it opens a text box
 * to try the real thing.
 */
class KeyboardPreview(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {
    private var keyboard: KeyboardView? = null
    private var bar: SuggestionBar? = null

    init {
        layoutResource = R.layout.pref_keyboard_preview
        isSelectable = false
        isPersistent = false
    }

    private var loader: com.metrowin.keyboard.ui.ImageLoader? = null
    private var picture: android.graphics.Bitmap? = null
    private var requested: Long? = null
    private var loading = false

    private val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refresh() }

    override fun onAttached() {
        super.onAttached()
        KeyboardApp.of(context).prefs.sp.registerOnSharedPreferenceChangeListener(listener)
    }

    override fun onDetached() {
        KeyboardApp.of(context).prefs.sp.unregisterOnSharedPreferenceChangeListener(listener)
        loader?.shutdown()
        loader = null
        requested = null
        loading = false
        picture = null
        keyboard = null
        bar = null
        super.onDetached()
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val frame = holder.itemView as FrameLayout
        if (frame.childCount == 0) {
            val kb = KeyboardView(context).apply { isEnabled = false }
            val b = SuggestionBar(context)
            val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            column.addView(b, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            column.addView(kb, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            // The preview shows; it does not type.
            column.setOnTouchListener { _, _ -> true }
            frame.addView(column, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        val content = frame.getChildAt(0) as LinearLayout
        bar = content.getChildAt(0) as SuggestionBar
        keyboard = content.getChildAt(1) as KeyboardView
        frame.contentDescription = context.getString(R.string.keyboard_preview_title)
        content.importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        refresh()
    }

    fun refresh() {
        val kb = keyboard ?: return
        val app = KeyboardApp.of(context)
        val p = app.prefs
        val layout = app.layouts.get(p.currentLanguage ?: p.languages.first()) ?: app.layouts.forLanguage(java.util.Locale.getDefault().language)
        val palette = KeyboardTheme.resolve(context, p, KeyboardTheme.isSystemDark(context), null, if (p.usePictureAccent && p.imageBackground) p.pictureAccent else 0)
        val file = BackgroundImage.file(context)
        val stamp = if (p.imageBackground && !p.highContrast) file.lastModified().takeIf { it > 0L } else null
        if (requested != stamp) {
            requested = stamp
            loading = stamp != null
            loader?.shutdown()
            loader = null
            picture = null
            if (stamp != null) {
                val images = com.metrowin.keyboard.ui.ImageLoader(context.applicationContext)
                loader = images
                images.load(android.net.Uri.fromFile(file).toString(), 720) { loaded ->
                    if (loader === images) {
                        loading = false
                        picture = loaded
                        refresh()
                    }
                }
            }
        }
        val mode = p.keyboardBackdrop.effective(palette, loading || picture != null)
        val colors = palette.copy(scene = mode != com.metrowin.keyboard.theme.BackdropMode.NONE)
        kb.setColors(colors)
        kb.setBackgroundImage(picture, p.imageDim, mode, kb.parent as android.view.View)
        val land = context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val separate = land && p.separateLand
        val width = if (separate) p.keyboardWidthLand else p.keyboardWidth
        val oneHand = p.oneHand != "off"
        kb.setMetrics(if (land) p.keyHeightLand else p.keyHeight, if (separate) p.keyGapLand else p.keyGap,
            if (oneHand) minOf(width, 78) else width, if (oneHand) p.oneHand else p.keyboardAlign)
        kb.setExtras(p.keyTextScale, p.touchMinMs, p.previewDigits, p.highContrast)
        kb.setStick(p.stick, p.stickSide == "right", if (p.stickSync) 0 else p.stickColor)
        bar?.setBarHeight(when (p.barSize) { "small" -> 38f; "large" -> 54f; else -> 46f })
        bar?.setMenuButton(!p.spaceTask)
        kb.setBehavior(false, p.longPressMs, false, false, p.keyHints, false)
        // The same decision as the keyboard's own: the preview shows the halves when they are what the keyboard will do.
        val split = when (p.splitMode) { "on" -> true; "off" -> false; else -> context.resources.configuration.smallestScreenWidthDp >= 600 }
        kb.setSplit(split, p.splitGap)
        kb.setPage(KeyboardBuilder.letters(layout, if (separate) p.numberRowLand else p.numberRow, p.keyHints, p.languages.size > 1 && p.languageKey, split = split, arrangement = p.arrangement))
        kb.setLanguageName(layout.name)
        bar?.setColors(colors)
        bar?.setSlots(listOf(Slot("hello"), Slot("world", best = true), Slot("keyboard")))
        bar?.setQuickTool(com.metrowin.keyboard.ui.Tool.quickFrom(p.quickTool)); bar?.setMicButton(p.micButton)
        kb.requestLayout()
    }
}
