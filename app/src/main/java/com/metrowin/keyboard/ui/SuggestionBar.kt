package com.metrowin.keyboard.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.text.TextPaint
import android.text.TextUtils
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import com.metrowin.keyboard.theme.ColorMath
import com.metrowin.keyboard.theme.KeyboardColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sin

/** What the toolbox offers. The same list feeds the quick button setting. */
enum class Tool(val code: String, val icon: Icon) {
    CLIPBOARD("clipboard", Icon.CLIPBOARD), TRANSLATE("translate", Icon.TRANSLATE), GIF("gif", Icon.GIF), EMOJI("emoji", Icon.EMOJI),
    MIC("mic", Icon.MIC), EDIT("edit", Icon.EDIT), HELP("help", Icon.HELP), SETTINGS("settings", Icon.SETTINGS);

    companion object {
        fun from(code: String?) = entries.firstOrNull { it.code == code } ?: CLIPBOARD

        /** The tool of the quick button, or null when the setting is "none": then there is no quick button and the suggestions have its room. */
        fun quickFrom(code: String?): Tool? = if (code == "none") null else from(code)
    }
}

/**
 * One of the three places of the bar. [best] is the word that space will insert; [literal] is exactly what was typed; [span] (Japanese)
 * is how many kana of the reading it takes.
 */
data class Slot(
    val text: String, val best: Boolean = false, val literal: Boolean = false, val phrase: Boolean = false, val emoji: Boolean = false,
    val span: Int = 0,
    /** Takes back the last automatic correction. */ val undo: Boolean = false,
    /** A code that was just copied (a one-time password), offered as a key. */ val otp: Boolean = false,
    /** A word already in the text that [text] replaces (the suggestions for a word the cursor is on). */ val replaces: String? = null,
    /** The live translation of the sentence being typed. */ val translated: Boolean = false,
    /** A name from the contacts, offered after an @. */ val contact: Boolean = false,
    /** Valid only for the Japanese suggestion request which produced this slot. */
    val japaneseRequest: Int? = null,
)

/**
 * The strip above the keys, laid out like an app bar. On the left the microphone (always, if the setting is on; while dictating it
 * is the one in colour) and the three dots that open the toolbox; in the middle the suggestions (or the tools, when the toolbox is
 * open); on the right a quick button that goes straight to one tool, with a dot when something new was copied, unless the setting
 * says there is none. The middle is a strip of suggestions: up to three, five or seven can be visible depending on screen width and
 * the length of their words. The word the keyboard is going to use stays in bold in the middle, with its neighbours either side.
 * The finger slides the strip sideways to bring further candidates into view, the likeliest nearest. The strip is not locked to pages: it goes where the finger takes it and where a flick throws it, but the bold word has a
 * notch, a shallow dip that holds the strip a little as it passes and catches it if it is slow, with a strong tick of vibration (the
 * other words give a light one as they pass the middle). The buttons at the two ends stay where they are. Dictation replaces the
 * middle with "Listening…" and a flat Metro waveform of what the microphone hears. A short status text (a GIF search) can take the
 * middle too. A list in order of preference (Japanese conversions, emoji found by ":dog") is the same strip from the left, without the
 * notch. A word that replaces another one, appears or
 * goes fades (a short cross-fade); a word that is only getting longer or shorter as it is typed changes at once.
 */
class SuggestionBar(context: Context) : View(context) {
    interface Listener {
        fun onSlot(slot: Slot)
        fun onTool(tool: Tool)
        /** A suggestion was held: add the typed word to the dictionary, or forget a learned one. */
        fun onSlotLong(slot: Slot) {}
        /** The status text (listening...) was tapped. */
        fun onStatusTap() {}
    }

    var listener: Listener? = null
    private var colors: KeyboardColors? = null
    private var slots: List<Slot?> = listOf(null, null, null)
    private var more: List<Slot> = emptyList()   // candidates beyond the three primary positions; they go either side, alternately
    private var ranked = false                   // a list in order of preference (Japanese conversions, emoji) rather than the word and its neighbours
    private var toolsOpen = false
    private var menuButton = true             // the three dots; left out when SpaceTask is the menu
    private var micButton = false             // the microphone always there at the far left
    private var status: String? = null
    private var voiceActive = false
    private var voiceLabel = "Listening"
    private var voicePhase = 0f
    private var voiceAnim: ValueAnimator? = null
    private val levels = FloatArray(LEVELS)      // what the microphone heard, newest last
    private var quick: Tool? = Tool.CLIPBOARD
    // The cursor compass temporarily replaces drawing of the whole bar, without changing its suggestions or controls.
    private var cursorCompassEnabled = false
    private var cursorCompassActive = false
    private var cursorX = 0
    private var cursorY = 0
    private var badge = false
    private var pressedIndex = NONE
    private var downY = 0f
    private var heldFired = false
    private var collapsed = false
    private var heightDp = 46f
    private val hold = Runnable { held() }
    private var downX = 0f
    private var dragging = false
    private var ignoreTouchesUntilUp = false
    private val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop
    // The fade of the three cells. [slots] is always where the bar is going (what the tests and the touches see); these only say how
    // it is drawn on the way: the word that was in a cell fades out ([ghost]) while the new one fades in, over one shared progress.
    private var fadeOn = true
    private var fade = 1f
    private var fadeAnim: ValueAnimator? = null
    private val ghost = arrayOfNulls<Slot>(3)
    private val ghostStart = FloatArray(3)        // how visible the leaving word was when the change came
    private val curStart = FloatArray(3) { 1f }   // how visible the arriving word was when the change came
    private var intro = 1f                        // the suggestions fade in once when the keyboard first appears (turnstile setting)
    private var introAnim: ValueAnimator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val icon = Paint(Paint.ANTI_ALIAS_FLAG)
    // The compass is a scrolling heading tape. Animations are finite: no per-frame loop runs while the stick is held.
    private var compassTransition = 0f
    private var compassTransitionAnim: ValueAnimator? = null
    private var compassDisplayedX = 0f
    private var compassDisplayedY = 0f
    private var compassCoordinatesAnim: ValueAnimator? = null
    private var compassNeedleAngle = 0f
    private var compassNeedleAnim: ValueAnimator? = null
    private var compassPulse = 0f
    private var compassPulseAnim: ValueAnimator? = null
    private var compassGradient: LinearGradient? = null
    private var compassGradientWidth = -1
    private var compassGradientHeight = -1
    private var compassGradientAccent = 0
    private val compassBackground = Paint(Paint.ANTI_ALIAS_FLAG)
    private val compassPanel = Paint(Paint.ANTI_ALIAS_FLAG)
    private val compassText = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val compassGuide = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    // The tool the quick button already offers is not repeated in the toolbox, nor the microphone when it has its own place.
    private val tools get() = Tool.entries.filter { it != quick && !(micButton && it == Tool.MIC) }

    fun setColors(c: KeyboardColors) { if (colors == c) return; colors = c; invalidate() }

    /**
     * The three suggestions of the bar (the one in the middle is the word the keyboard is going to use) and, after them, [extra] ones that
     * lie either side, further out, and come into view when the finger slides the strip. With [ranked] the suggestions are a list in order of
     * preference, from the left, and the ones in [extra] follow it.
     */
    fun setSlots(s: List<Slot?>, extra: List<Slot> = emptyList(), ranked: Boolean = false) {
        val old = slots
        val changed = s != old || extra != more || ranked != this.ranked
        // A delayed conversion can replace the item at the pressed index before ACTION_UP.
        // Cancel only a pending candidate tap. Leave gestures and the fixed buttons alone.
        if (changed && fingerDown && !dragging && pressedIndex >= 0 && !toolsOpen &&
            (old.any { it?.japaneseRequest != null } || s.any { it?.japaneseRequest != null })) {
            removeCallbacks(hold)
            pressedIndex = NONE
        }
        more = extra; this.ranked = ranked
        if (s != old) { slots = s; beginFade(old, s) }
        if (changed) {
            rebuildStrip()
            if (width > 0) layoutStrip()
            // New words: the strip glides back to its rest, silently (the finger is not on it, so no vibration), unless a finger is moving it.
            if (!(fingerDown && dragging) && (flying || physics.position != 0f)) { physics.returnToRest(); startFling() }
        }
        if (!toolsOpen) invalidate()
    }

    /** Do not fade text from a previous editor or privacy context into the new one. */
    internal fun clearImmediately() {
        setSlots(listOf(null, null, null))
        endFade()
        invalidate()
    }

    /** Whether the suggestions fade in and out (a setting). */
    fun setFade(on: Boolean) { if (fadeOn != on) { fadeOn = on; if (!on) endFade() } }

    private fun curAlpha(i: Int) = curStart[i] + (1f - curStart[i]) * fade
    private fun ghostAlpha(i: Int) = ghostStart[i] * (1f - fade)

    private fun endFade() {
        val a = fadeAnim; fadeAnim = null; a?.cancel()
        fade = 1f
        for (i in 0 until 3) { ghost[i] = null; ghostStart[i] = 0f; curStart[i] = 1f }
        invalidate()
    }

    /** Typing on in the same word: "hel" becoming "hell" is not a new suggestion, and fading it at every key would only blur the bar. */
    private fun continues(o: Slot, n: Slot): Boolean {
        if (o.emoji || n.emoji || o.phrase != n.phrase || o.text.isEmpty() || n.text.isEmpty()) return false
        return o.text.startsWith(n.text, ignoreCase = true) || n.text.startsWith(o.text, ignoreCase = true)
    }

    private fun beginFade(old: List<Slot?>, new: List<Slot?>) {
        // Nothing to see (not on screen, or another look of the bar), or the sliding row of emoji: no fade.
        if (!fadeOn || !isAttachedToWindow || toolsOpen || status != null || old.size > 3 || new.size > 3) { if (fade < 1f) endFade(); return }
        // How visible each cell is right now, before this change, so that a change in the middle of a fade carries on from there.
        val cur = FloatArray(3) { curAlpha(it) }
        val gone = FloatArray(3) { ghostAlpha(it) }
        var moving = false
        for (i in 0 until 3) {
            val o = old.getOrNull(i); val n = new.getOrNull(i)
            if (o == n || (o != null && n != null && continues(o, n))) {
                // The same word, or the same word going on: no new fade, but one already running goes on from where it is.
                curStart[i] = cur[i]; ghostStart[i] = gone[i]
                if (cur[i] < 0.99f || (ghost[i] != null && gone[i] > 0.01f)) moving = true
            } else {
                ghost[i] = o; ghostStart[i] = if (o != null) cur[i] else 0f
                curStart[i] = if (n != null) 0f else 1f
                moving = true
            }
        }
        val previous = fadeAnim; fadeAnim = null; previous?.cancel()
        if (!moving) { fade = 1f; return }
        fade = 0f
        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = FADE_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener { fade = it.animatedValue as Float; invalidate() }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: Animator) {
                    // A fade that was replaced by a newer one must not clear the newer one's state.
                    if (fadeAnim !== a) return
                    fadeAnim = null; fade = 1f
                    for (i in 0 until 3) { ghost[i] = null; ghostStart[i] = 0f; curStart[i] = 1f }
                    invalidate()
                }
            })
        }
        // Assigned before it starts: with the system's animations turned off it ends at once, and its end must find itself current.
        fadeAnim = anim
        anim.start()
    }

    /**
     * The words fade in once, a little after the keyboard appears (the turnstile setting): they come last, when the keys are already
     * there. Only the words: the buttons are in place from the start.
     */
    fun playIntro() {
        introAnim?.let { introAnim = null; it.cancel() }
        if (!isAttachedToWindow) { intro = 1f; return }
        intro = 0f
        invalidate()
        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = INTRO_DELAY_MS
            duration = INTRO_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener { intro = it.animatedValue as Float; invalidate() }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: Animator) { if (introAnim === a) introAnim = null; if (introAnim == null) { intro = 1f; invalidate() } }
            })
        }
        introAnim = anim
        anim.start()
    }

    override fun onDetachedFromWindow() {
        endFade(); stopVoiceAnim(); stopStrip()
        introAnim?.let { introAnim = null; it.cancel() }; intro = 1f
        compassTransitionAnim?.let { compassTransitionAnim = null; it.cancel() }
        compassCoordinatesAnim?.let { compassCoordinatesAnim = null; it.cancel() }
        compassNeedleAnim?.let { compassNeedleAnim = null; it.cancel() }
        compassPulseAnim?.let { compassPulseAnim = null; it.cancel() }
        compassTransition = if (cursorCompassEnabled && cursorCompassActive) 1f else 0f
        compassPulse = 0f
        super.onDetachedFromWindow()
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (voiceActive) startVoiceAnim() }

    internal fun slotsForTest() = slots
    internal fun moreForTest() = more
    internal fun stripForTest() = items.map { it.slot }
    internal fun stripPositionForTest() = physics.position
    internal fun stripScrollsForTest() = canScroll
    internal fun fadingForTest() = fadeAnim != null

    fun setStatus(text: String?) { status = text; invalidate() }

    /** Enables the optional compass; disabling it animates back to the ordinary suggestion bar. */
    fun setCursorCompassEnabled(on: Boolean) {
        if (cursorCompassEnabled == on) return
        cursorCompassEnabled = on
        if (!on) {
            cursorCompassActive = false
            contentDescription = null
            animateCompassTransition(0f)
        }
        invalidate()
    }

    /** Starts or ends the compass display. Each new hold starts at the relative origin (0, 0). */
    fun setCursorCompassActive(on: Boolean) {
        if (on && !cursorCompassEnabled) return
        if (cursorCompassActive == on) return
        cursorCompassActive = on
        if (on) {
            cursorX = 0; cursorY = 0
            compassDisplayedX = 0f; compassDisplayedY = 0f
            compassNeedleAngle = 0f
            animateCompassNeedle(0f, 0f)
            // A gesture already in progress must not complete against the now-hidden suggestion bar.
            if (fingerDown) {
                ignoreTouchesUntilUp = true
                removeCallbacks(hold)
                fingerDown = false; dragging = false; heldFired = false; pressedIndex = NONE
                tracker?.recycle(); tracker = null
            }
            updateCompassDescription()
            animateCompassTransition(1f)
        } else {
            contentDescription = null
            animateCompassTransition(0f)
        }
        invalidate()
    }

    private fun animateCompassTransition(target: Float) {
        compassTransitionAnim?.let { compassTransitionAnim = null; it.cancel() }
        if (!isAttachedToWindow) {
            compassTransition = target
            invalidate()
            return
        }
        val animator = ValueAnimator.ofFloat(compassTransition, target).apply {
            duration = COMPASS_TRANSITION_MS
            interpolator = DecelerateInterpolator(1.7f)
            addUpdateListener { compassTransition = it.animatedValue as Float; invalidate() }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (compassTransitionAnim !== animation) return
                    compassTransitionAnim = null
                    compassTransition = target
                    invalidate()
                }
            })
        }
        compassTransitionAnim = animator
        animator.start()
    }

    private fun animateCompassNeedle(dx: Float, dy: Float) {
        val target = if (dx == 0f && dy == 0f) 0f else Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
        compassNeedleAnim?.let { compassNeedleAnim = null; it.cancel() }
        var delta = (target - compassNeedleAngle) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        val start = compassNeedleAngle
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = COMPASS_NEEDLE_MS
            interpolator = DecelerateInterpolator(1.8f)
            addUpdateListener {
                compassNeedleAngle = start + delta * (it.animatedValue as Float)
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (compassNeedleAnim !== animation) return
                    compassNeedleAnim = null
                    compassNeedleAngle = start + delta
                    invalidate()
                }
            })
        }
        compassNeedleAnim = animator
        animator.start()
    }

    private fun animateCompassCoordinates() {
        compassCoordinatesAnim?.let { compassCoordinatesAnim = null; it.cancel() }
        val fromX = compassDisplayedX
        val fromY = compassDisplayedY
        val toX = cursorX.toFloat()
        val toY = cursorY.toFloat()
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = COMPASS_COORDINATES_MS
            interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener {
                val p = it.animatedValue as Float
                compassDisplayedX = fromX + (toX - fromX) * p
                compassDisplayedY = fromY + (toY - fromY) * p
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (compassCoordinatesAnim !== animation) return
                    compassCoordinatesAnim = null
                    compassDisplayedX = toX
                    compassDisplayedY = toY
                    invalidate()
                }
            })
        }
        compassCoordinatesAnim = animator
        animator.start()
    }

    private fun pulseCompass() {
        compassPulseAnim?.let { compassPulseAnim = null; it.cancel() }
        val animator = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = COMPASS_PULSE_MS
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener { compassPulse = it.animatedValue as Float; invalidate() }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (compassPulseAnim !== animation) return
                    compassPulseAnim = null
                    compassPulse = 0f
                    invalidate()
                }
            })
        }
        compassPulseAnim = animator
        animator.start()
    }

    /** Adds the actual cursor steps emitted by the pointing stick, not raw finger displacement. */
    fun moveCursorCompass(dx: Int, dy: Int) {
        if (!cursorCompassEnabled || !cursorCompassActive || (dx == 0 && dy == 0)) return
        cursorX = (cursorX.toLong() + dx).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
        cursorY = (cursorY.toLong() + dy).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
        updateCompassDescription()
        animateCompassCoordinates()
        animateCompassNeedle(dx.toFloat(), dy.toFloat())
        pulseCompass()
        invalidate()
    }

    private fun updateCompassDescription() {
        contentDescription = "Cursor movement, X ${compassValue(cursorX)}, Y ${compassValue(cursorY)}"
    }

    private fun compassValue(value: Int): String {
        val sign = if (value < 0) "−" else "+"
        return sign + kotlin.math.abs(value.toLong()).toString().padStart(3, '0')
    }

    internal fun cursorCompassActiveForTest() = cursorCompassActive
    internal fun cursorCompassValuesForTest() = intArrayOf(cursorX, cursorY)
    internal fun cursorCompassTransitionForTest() = compassTransition
    internal fun cursorCompassNeedleAngleForTest() = compassNeedleAngle

    /** Dictation is on: the microphone goes to the left in colour, "Listening…" and the waveform take the middle. */
    fun setVoiceActive(on: Boolean) {
        if (voiceActive == on) return
        voiceActive = on
        if (on) { toolsOpen = false; levels.fill(0f); startVoiceAnim() } else stopVoiceAnim()
        invalidate()
    }

    /** The word before the dots ("Listening"); the bar animates the dots itself. */
    fun setVoiceLabel(text: String) { voiceLabel = text; invalidate() }

    /** What the microphone hears, as the recogniser reports it (dB, about -2 for silence to 10 for a loud voice). */
    fun setVoiceLevel(db: Float) {
        System.arraycopy(levels, 1, levels, 0, LEVELS - 1)
        levels[LEVELS - 1] = ((db + 2f) / 12f).coerceIn(0f, 1f)
        if (voiceActive) invalidate()
    }

    private fun startVoiceAnim() {
        if (voiceAnim != null || !isAttachedToWindow) return
        voiceAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1300; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
            addUpdateListener { voicePhase = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    private fun stopVoiceAnim() { voiceAnim?.cancel(); voiceAnim = null }

    fun setQuickTool(t: Tool?) { if (quick != t) { quick = t; invalidate() } }
    fun setBadge(on: Boolean) { if (badge != on) { badge = on; invalidate() } }
    /** Whether the three dots (the toolbox) are there; without them the suggestions have the room. */
    fun setMenuButton(on: Boolean) { if (menuButton != on) { menuButton = on; if (!on) toolsOpen = false; invalidate() } }
    /** Whether the microphone is always there at the far left, as on Windows Phone 10. */
    fun setMicButton(on: Boolean) { if (micButton != on) { micButton = on; invalidate() } }
    fun setBarHeight(dp: Float) { if (heightDp != dp) { heightDp = dp; requestLayout() } }
    fun isCollapsed() = collapsed
    private fun collapse(on: Boolean) { if (collapsed != on) { collapsed = on; if (on) toolsOpen = false; requestLayout(); invalidate() } }
    fun toggleTools() { if (!menuShown()) return; toolsOpen = !toolsOpen; endFade() }
    fun closeTools() { if (toolsOpen) { toolsOpen = false; invalidate() } }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(if (collapsed) 16f else heightDp).toInt())

    // --- geometry -----------------------------------------------------------------------------------------------------

    private fun buttonWidth() = height * 1.1f
    private fun micShown() = micButton || voiceActive
    private fun menuShown() = menuButton && !voiceActive          // dictation takes the place of the three dots
    private fun menuLeft() = if (micShown()) buttonWidth() else 0f
    private fun leftWidth() = (if (micShown()) buttonWidth() else 0f) + (if (menuShown()) buttonWidth() else 0f)
    private fun rightWidth() = if (quick != null) buttonWidth() else 0f
    private fun middleWidth() = width - leftWidth() - rightWidth()

    // --- the strip ------------------------------------------------------------------------------------------------------

    /** One place of the strip: the suggestion in it (null: an empty one of the three of the word) and, for those three, which of them it is (for the fade). */
    private class Item(val slot: Slot?, val primary: Int)

    private var items: List<Item> = emptyList()
    private var leftCount = 0                  // how many suggestions lie before the three places of the word
    private var xs = FloatArray(0)             // where each item begins on the strip: 0 is the left edge of the first of the three, at rest
    private var ws = FloatArray(0)
    private var laidFor = -1f                  // the width of the middle that xs and ws were worked out for, and for which items
    private var laidHeight = -1f               // text measurement also depends on the measured bar height
    private var laidVersion = -1
    private var laidVisibleCount = -1
    private var version = 0
    private var canScroll = false
    private val physics = StripPhysics { tick(it) }
    private var flying = false
    private var lastFrame = 0L
    private var tracker: VelocityTracker? = null
    private var lastX = 0f
    private var downTime = 0L
    private var fingerDown = false
    private var caught = false                 // this touch stopped a strip that was still moving: it is not a tap on a word

    /** Where the vibration of the strip goes: (strength 0..1, milliseconds). The strong one is the bold word arriving in its notch. */
    var haptic: ((Float, Int) -> Unit)? = null

    private fun flat() = ranked || slots.size > 3

    /**
     * The width left for words, not the device's overall width: the microphone, toolbox and quick button have already been taken out.
     * A 72dp cell remains comfortable to read, so wider layouts grow from three to five and then seven suggestions.
     */
    private fun targetVisibleCount(w: Float): Int = when {
        w >= dp(SEVEN_SUGGESTIONS_MIN_DP) -> 7
        w >= dp(FIVE_SUGGESTIONS_MIN_DP) -> 5
        else -> 3
    }

    /** Width a candidate needs at the normal text size, including its horizontal breathing room. */
    private fun candidateWidth(item: Item, maxWidth: Float): Float {
        val slot = item.slot ?: return dp(48f).coerceAtMost(maxWidth)
        style(slot.best, slot.phrase)
        val textWidth = paint.measureText(shown(slot))
        return maxOf(dp(MIN_SUGGESTION_CELL_DP), textWidth + PAD * 1.6f).coerceAtMost(maxWidth)
    }

    /** The best ordinary suggestion stays centred; use a smaller odd window when its words need more room. */
    private fun centredVisibleCount(w: Float, itemCount: Int, pivot: Int): Int {
        val symmetric = 2 * minOf(pivot, itemCount - pivot - 1) + 1
        var count = minOf(targetVisibleCount(w), symmetric.coerceAtLeast(1))
        if (count % 2 == 0) count--

        while (count > 1) {
            val half = count / 2
            val first = pivot - half
            val last = pivot + half
            val required = (first..last).sumOf { candidateWidth(items[it], w).toDouble() }.toFloat()
            if (required <= w) break
            count -= 2
        }
        return count.coerceAtLeast(1)
    }

    /** Ranked lists start at the left, so remove trailing visible candidates until their full labels fit. */
    private fun rankedVisibleCount(w: Float, itemCount: Int): Int {
        var count = minOf(targetVisibleCount(w), itemCount).coerceAtLeast(1)
        while (count > 1) {
            val required = (0 until count).sumOf { candidateWidth(items[it], w).toDouble() }.toFloat()
            if (required <= w) break
            count--
        }
        return count
    }

    /**
     * The strip from the three suggestions and the others: the word the keyboard will use stays in the middle, and the others go either
     * side of the three, one on the left and one on the right in turn, in the order of their likelihood, so that the likeliest are the
     * nearest. A ranked list (and a long list of emoji) is simply in order from the left.
     */
    private fun rebuildStrip() {
        val list = ArrayList<Item>()
        if (flat()) {
            slots.forEach { if (it != null) list += Item(it, -1) }
            more.forEach { list += Item(it, -1) }
            leftCount = 0
        } else {
            val left = ArrayList<Slot>(); val right = ArrayList<Slot>()
            more.forEachIndexed { i, m -> if (i % 2 == 0) left += m else right += m }
            left.asReversed().forEach { list += Item(it, -1) }
            leftCount = left.size
            for (k in 0..2) list += Item(slots.getOrNull(k), k)
            right.forEach { list += Item(it, -1) }
        }
        items = list
        version++
    }

    private fun bestIndex() = if (!flat() && slots.getOrNull(1)?.best == true) leftCount + 1 else -1

    /** Works out where each item is on the strip, and tells the physics how far it goes and where its notch is. */
    private fun layoutStrip() {
        val w = middleWidth()

        // No usable middle area: invalidate the cached geometry and make sure no caller can mistake an old layout for a current one.
        // drawStrip() and indexAt() also guard this case before accessing the arrays.
        if (w <= 0f) {
            xs = FloatArray(0)
            ws = FloatArray(0)
            canScroll = false
            laidFor = -1f
            laidHeight = -1f
            laidVersion = -1
            laidVisibleCount = -1
            removeCallbacks(flingStep)
            flying = false
            physics.reset()
            return
        }

        // Before the first setSlots() call, items is empty. The normal (non-flat)
        // layout below reserves three primary cells and indexes xs[0..2], so it
        // must not run until rebuildStrip() has populated those placeholder items.
        // Also clear old physics stops so an empty strip cannot tick stale words.
        if (items.isEmpty()) {
            xs = FloatArray(0)
            ws = FloatArray(0)
            physics.configure(0f, 0f, 0f, maxOf(w / 3f, 1f), FloatArray(0), -1)
            physics.reset()
            canScroll = false
            laidFor = w
            laidHeight = height.toFloat()
            laidVersion = version
            laidVisibleCount = -1
            return
        }

        if (laidFor == w && laidHeight == height.toFloat() && laidVersion == version) return

        laidFor = w
        laidHeight = height.toFloat()
        laidVersion = version
        val n = items.size
        xs = FloatArray(n)
        ws = FloatArray(n)
        val lo: Float; val hi: Float
        val visibleCount: Int
        val unit: Float
        if (flat()) {
            val emojiRow = n > 0 && items.all { it.slot?.emoji == true }
            if (emojiRow) {
                // Emoji glyphs are compact and remain in equal cells; text candidates use measured, content-aware widths.
                visibleCount = maxOf(5, targetVisibleCount(w))
                val cell = w / visibleCount
                unit = cell
                var x = 0f
                for (i in 0 until n) {
                    xs[i] = x
                    ws[i] = cell
                    x += cell
                }
                lo = 0f
                hi = maxOf(0f, x - w)
            } else {
                visibleCount = rankedVisibleCount(w, n)
                val required = FloatArray(n) { candidateWidth(items[it], w) }
                val visibleWidth = (0 until visibleCount).sumOf { required[it].toDouble() }.toFloat()
                val extra = ((w - visibleWidth).coerceAtLeast(0f)) / visibleCount
                var x = 0f
                for (i in 0 until n) {
                    val cell = required[i] + if (i < visibleCount) extra else 0f
                    xs[i] = x
                    ws[i] = cell
                    x += cell
                }
                lo = 0f
                hi = maxOf(0f, x - w)
                unit = if (visibleCount == 1) required[0] else w / visibleCount
            }
        } else {
            val pivot = leftCount + 1
            visibleCount = centredVisibleCount(w, n, pivot)
            val half = visibleCount / 2
            val first = pivot - half
            val last = pivot + half
            val required = FloatArray(n) { candidateWidth(items[it], w) }
            val visibleWidth = (first..last).sumOf { required[it].toDouble() }.toFloat()
            val extra = ((w - visibleWidth).coerceAtLeast(0f)) / visibleCount

            // The selected window fills the viewport with the best suggestion at its centre. Longer words receive wider cells;
            // any remaining space is shared evenly so short suggestions do not bunch together.
            var x = 0f
            for (i in first..last) {
                val cell = required[i] + extra
                xs[i] = x
                ws[i] = cell
                x += cell
            }

            var left = 0f
            for (i in first - 1 downTo 0) {
                val cell = required[i]
                left -= cell
                xs[i] = left
                ws[i] = cell
            }
            lo = left

            var right = w
            for (i in last + 1 until n) {
                val cell = required[i]
                xs[i] = right
                ws[i] = cell
                right += cell
            }
            hi = right - w
            unit = if (visibleCount == 1) required[pivot] else w / visibleCount
        }
        // Each word is "in the middle" at the position that puts its middle in the middle of the bar; the bold one has the notch.
        val stops = FloatArray(n) { xs[it] + ws[it] / 2f - w / 2f }
        physics.configure(lo, hi, 0f, unit, stops, bestIndex())
        // Crossing a 3/5/7 threshold changes the strip's coordinate system. Re-centre rather than preserving a now-misleading offset.
        if (laidVisibleCount >= 0 && laidVisibleCount != visibleCount) {
            removeCallbacks(flingStep)
            flying = false
            physics.reset()
        }
        laidVisibleCount = visibleCount
        canScroll = hi - lo > 0.5f
    }

    private fun scrollable() = canScroll && !toolsOpen && status == null && !voiceActive && !collapsed

    private fun tick(t: StripPhysics.Tick) {
        val sink = haptic
        when (t) {
            StripPhysics.Tick.NOTCH -> if (sink != null) sink(0.9f, 16) else performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
            StripPhysics.Tick.ITEM -> sink?.invoke(0.17f, 6)
        }
    }

    private val flingStep = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtimeNanos()
            val dt = ((now - lastFrame) / 1e9f).coerceIn(0f, 0.05f)
            lastFrame = now
            val going = physics.step(dt)
            invalidate()
            if (going) postOnAnimation(this) else flying = false
        }
    }

    private fun startFling() {
        if (flying) return
        flying = true; lastFrame = SystemClock.elapsedRealtimeNanos()
        postOnAnimation(flingStep)
    }

    private fun stopStrip() { removeCallbacks(flingStep); flying = false; physics.grab(); tracker?.recycle(); tracker = null }

    // --- drawing --------------------------------------------------------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        val c = colors ?: return
        val transition = compassTransition.coerceIn(0f, 1f)
        if (transition <= 0.001f) {
            drawStandardBar(canvas, c)
        } else {
            if (transition < 0.999f) {
                val alpha = ((1f - transition) * 255f).roundToInt().coerceIn(0, 255)
                val save = canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), alpha)
                drawStandardBar(canvas, c)
                canvas.restoreToCount(save)
            }
            drawCursorCompass(canvas, c, transition)
        }
    }

    /** Draws the existing suggestion bar unchanged. During the compass transition it cross-fades underneath the HUD. */
    private fun drawStandardBar(canvas: Canvas, c: KeyboardColors) {
        canvas.drawColor(c.bar)
        val h = height.toFloat()
        if (collapsed) {
            fill.color = ColorMath.withAlpha(c.text, 0x70)
            canvas.drawRoundRect(width / 2f - dp(22f), h / 2f - dp(2f), width / 2f + dp(22f), h / 2f + dp(2f), dp(2f), dp(2f), fill)
            return
        }
        val bw = buttonWidth()
        if (micShown()) {
            if (pressedIndex == MIC) highlight(canvas, c, 0f, bw)
            icon.color = if (voiceActive) c.accent else c.text
            Icons.draw(canvas, Icon.MIC, bw / 2f, h / 2f, h * 0.42f, icon)
        }
        if (menuShown()) {
            val ml = menuLeft()
            if (pressedIndex == LEFT) highlight(canvas, c, ml, ml + bw)
            icon.color = if (toolsOpen) c.accent else c.subtle
            Icons.draw(canvas, Icon.ELLIPSIS, ml + bw / 2f, h / 2f, h * 0.42f, icon)
        }

        // The quick button, drawn where the Windows Phone app bar keeps its main action.
        val q = quick
        if (q != null) {
            val qx = width - bw
            if (pressedIndex == QUICK) highlight(canvas, c, qx, width.toFloat())
            icon.color = c.text
            Icons.draw(canvas, q.icon, qx + bw / 2f, h / 2f, h * 0.42f, icon)
            if (badge) { fill.color = c.accent; canvas.drawCircle(qx + bw / 2f + h * 0.2f, h / 2f - h * 0.2f, h * 0.075f, fill) }
        }

        val x0 = leftWidth()
        val w = middleWidth()
        if (voiceActive) { drawVoice(canvas, c, x0, w); return }
        val text = status
        if (text != null) { drawText(canvas, text, x0 + w / 2f, h / 2f, w - PAD, c.text, false, false); return }
        if (toolsOpen) {
            val cell = w / tools.size
            tools.forEachIndexed { i, t ->
                if (pressedIndex == i) highlight(canvas, c, x0 + cell * i, x0 + cell * (i + 1))
                icon.color = c.text
                Icons.draw(canvas, t.icon, x0 + cell * i + cell / 2f, h / 2f, h * 0.4f, icon)
            }
            return
        }
        drawStrip(canvas, c, x0, w)
    }

    /** A scrolling game-style heading tape, with a fixed centre marker and relative X/Y readouts. */
    private fun drawCursorCompass(canvas: Canvas, c: KeyboardColors, transition: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val alpha = (transition * 255f).roundToInt().coerceIn(0, 255)
        val layer = canvas.saveLayerAlpha(0f, 0f, w, h, alpha)
        val lift = (1f - transition) * dp(4f)
        val scale = 0.985f + transition * 0.015f
        canvas.save()
        canvas.translate(0f, lift)
        canvas.scale(1f, scale, w / 2f, h / 2f)

        // Dark, translucent instrument surface with a restrained accent tint.
        if (compassGradient == null || compassGradientWidth != width || compassGradientHeight != height || compassGradientAccent != c.accent) {
            val start = ColorMath.mix(0xFF07121E.toInt(), c.accent, 0.075f)
            val end = ColorMath.mix(0xFF162638.toInt(), c.accent, 0.035f)
            compassGradient = LinearGradient(0f, 0f, w, 0f, start, end, Shader.TileMode.CLAMP)
            compassGradientWidth = width
            compassGradientHeight = height
            compassGradientAccent = c.accent
        }
        compassBackground.shader = compassGradient
        canvas.drawRect(0f, 0f, w, h, compassBackground)
        compassBackground.shader = null

        val cx = w * 0.5f
        val heading = normalizeBearing(compassNeedleAngle)
        val pixelsPerDegree = w / COMPASS_TAPE_DEGREES
        val halfRange = w / (2f * pixelsPerDegree)
        val tickBase = h * 0.61f
        val labelBaseline = h * 0.78f
        val coordinateBaseline = h * 0.955f

        // A low central glow follows the movement pulse without obscuring the moving scale.
        val glowAlpha = (0x0C + compassPulse * 0x20).roundToInt().coerceIn(0, 0x30)
        compassPanel.style = Paint.Style.FILL
        compassPanel.color = ColorMath.withAlpha(c.accent, glowAlpha)
        canvas.drawRoundRect(cx - dp(48f), dp(1.5f), cx + dp(48f), h - dp(1.5f), dp(6f), dp(6f), compassPanel)

        // Thin upper/lower rails make the bar read as a single HUD instrument.
        compassPanel.color = 0x26FFFFFF
        canvas.drawRect(0f, 0f, w, dp(0.7f), compassPanel)
        compassPanel.color = 0x40000000
        canvas.drawRect(0f, h - dp(0.8f), w, h, compassPanel)

        // The bearing tape moves beneath a stationary centre marker, like a modern FPS compass.
        compassGuide.strokeWidth = dp(0.7f)
        compassGuide.strokeCap = Paint.Cap.SQUARE
        compassGuide.color = 0x426E879F
        canvas.drawLine(dp(5f), tickBase, w - dp(5f), tickBase, compassGuide)

        val cardinalLabels = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        for (tickBearing in 0 until 360 step COMPASS_TAPE_TICK_DEGREES) {
            val delta = shortestBearingDelta(tickBearing.toFloat(), heading)
            if (abs(delta) > halfRange + 0.01f) continue

            val x = cx + delta * pixelsPerDegree
            val isCardinal = tickBearing % 45 == 0
            val isMajor = tickBearing % 15 == 0
            val fade = (1f - (abs(delta) / (halfRange + 1f)) * 0.52f).coerceIn(0.30f, 1f)
            val alphaScale = (fade * 255f).roundToInt()
            val tickTop = when {
                isCardinal -> dp(9f)
                isMajor -> dp(12f)
                else -> dp(19f)
            }

            compassGuide.color = ColorMath.withAlpha(
                if (isCardinal) 0xFFE0EAF4.toInt() else if (isMajor) 0xFFB7C7D8.toInt() else 0xFF7B91A6.toInt(),
                (alphaScale * if (isCardinal) 0.92f else if (isMajor) 0.72f else 0.42f).roundToInt()
            )
            compassGuide.strokeWidth = when {
                isCardinal -> dp(1.35f)
                isMajor -> dp(1.05f)
                else -> dp(0.7f)
            }
            canvas.drawLine(x, tickTop, x, tickBase, compassGuide)

            if (isMajor) {
                compassText.textAlign = Paint.Align.CENTER
                compassText.typeface = Typeface.create("sans-serif", if (isCardinal) Typeface.BOLD else Typeface.NORMAL)
                compassText.textSize = dp(if (isCardinal) 8.2f else 7.1f)
                compassText.color = ColorMath.withAlpha(
                    if (isCardinal) 0xFFEAF2FA.toInt() else 0xFFAFC0D1.toInt(),
                    (alphaScale * if (isCardinal) 0.96f else 0.78f).roundToInt()
                )
                val label = if (isCardinal) cardinalLabels[(tickBearing / 45) % cardinalLabels.size]
                    else tickBearing.toString().padStart(3, '0')
                canvas.drawText(label, x, labelBaseline, compassText)
            }
        }

        // A subtle luminous guide drops from the fixed diamond to the tape's baseline.
        compassGuide.color = ColorMath.withAlpha(c.accent, (0x88 + compassPulse * 0x55).roundToInt().coerceIn(0, 0xDD))
        compassGuide.strokeWidth = dp(1f + compassPulse * 0.45f)
        canvas.drawLine(cx, dp(7f), cx, tickBase + dp(1.5f), compassGuide)

        // Fixed diamond marker, visually separated from the moving degree scale.
        val markerY = dp(5f)
        canvas.save()
        canvas.rotate(45f, cx, markerY)
        compassPanel.color = ColorMath.withAlpha(c.accent, (0xD8 + compassPulse * 0x27).roundToInt().coerceIn(0, 255))
        canvas.drawRoundRect(cx - dp(3.1f), markerY - dp(3.1f), cx + dp(3.1f), markerY + dp(3.1f), dp(0.8f), dp(0.8f), compassPanel)
        canvas.restore()

        // The current bearing sits directly under the marker; coordinates remain visible at both ends.
        val bearingText = normalizeBearing(heading).roundToInt().mod(360).toString().padStart(3, '0') + "°"
        compassText.typeface = Typeface.create("sans-serif-monospace", Typeface.BOLD)
        compassText.textSize = dp(9.2f)
        compassText.textAlign = Paint.Align.CENTER
        compassText.color = 0xFFF3F7FC.toInt()
        canvas.drawText(bearingText, cx, coordinateBaseline, compassText)

        compassText.typeface = Typeface.create("sans-serif-monospace", Typeface.BOLD)
        compassText.textSize = dp(8.0f)
        compassText.textAlign = Paint.Align.LEFT
        compassText.color = 0xFFB8C8D8.toInt()
        canvas.drawText("X ${compassValue(compassDisplayedX.roundToInt())}", dp(10f), coordinateBaseline, compassText)
        compassText.textAlign = Paint.Align.RIGHT
        canvas.drawText("Y ${compassValue(compassDisplayedY.roundToInt())}", w - dp(10f), coordinateBaseline, compassText)
        compassText.textAlign = Paint.Align.CENTER

        canvas.restore()
        canvas.restoreToCount(layer)
    }

    private fun normalizeBearing(degrees: Float): Float = ((degrees % 360f) + 360f) % 360f

    private fun shortestBearingDelta(bearing: Float, heading: Float): Float =
        ((bearing - heading + 540f) % 360f) - 180f

    private fun tint(c: KeyboardColors, s: Slot, alpha: Float): Int {
        // The word space will insert is in the accent colour, unless that colour would not read on this bar.
        val readable = ColorMath.luminance(c.accent).let { abs(it - ColorMath.luminance(c.bar)) > 0.12 }
        val base = if (s.best && readable) c.accent else c.text
        val a = alpha * intro
        return if (a >= 0.99f) base else ColorMath.withAlpha(base, (a * 255f).toInt())
    }

    /** The strip: each suggestion in its place, the three of the word with their fade, the words that lie beyond coming into view as it slides. */
    private fun drawStrip(canvas: Canvas, c: KeyboardColors, x0: Float, w: Float) {
        // The middle can temporarily have no room (for example, during a width/layout transition).
        if (w <= 0f) return

        // Always update the layout, even when the strip is empty, so StripPhysics cannot retain stale stops.
        layoutStrip()
        if (items.isEmpty()) return

        // Never index geometry arrays unless they contain an entry for every strip item.
        if (xs.size != items.size || ws.size != items.size) return

        val h = height.toFloat()
        val pos = physics.position
        canvas.save()
        canvas.clipRect(x0, 0f, x0 + w, h)
        for (i in items.indices) {
            val left = x0 + xs[i] - pos
            val right = left + ws[i]
            if (right <= x0 || left >= x0 + w) continue
            val item = items[i]
            val s = item.slot
            val g = if (item.primary >= 0) ghost[item.primary] else null
            if (s == null && g == null) continue
            // A word that is only partly in view is dimmer, the less of it the dimmer, so that the edge of the bar is soft.
            val seen = ((minOf(right, x0 + w) - maxOf(left, x0)) / ws[i]).coerceIn(0f, 1f)
            val soft = if (seen >= 0.999f) 1f else seen * seen
            val cx = left + ws[i] / 2f
            val room = ws[i] - PAD
            if (s != null && pressedIndex == i) highlight(canvas, c, left, right)
            if (g != null) { val a = ghostAlpha(item.primary) * soft; if (a > 0.01f) drawText(canvas, shown(g), cx, h / 2f, room, tint(c, g, a), g.best, g.phrase, preserveWholeText = true) }
            if (s != null) {
                val a = (if (item.primary >= 0) curAlpha(item.primary) else 1f) * soft
                if (a > 0.01f) {
                    if (s.emoji && flat()) drawEmoji(canvas, s.text, cx, h / 2f, ColorMath.withAlpha(c.text, (a * 255f).toInt()))
                    else drawText(canvas, shown(s), cx, h / 2f, room, tint(c, s, a), s.best, s.phrase, preserveWholeText = true)
                }
            }
        }
        canvas.restore()
        if (canScroll && items.size <= 14) drawStripDots(canvas, c, x0, w)
    }

    /** Small dots under the words, one for each, the ones near the middle brighter: where the strip is, and that there is more of it. The bold word's is in colour. */
    private fun drawStripDots(canvas: Canvas, c: KeyboardColors, x0: Float, w: Float) {
        val n = items.size
        if (n == 0 || xs.size != n || ws.size != n || w <= 0f) return

        val r = dp(1.5f); val step = dp(8f)
        val cx = x0 + w / 2f - (n - 1) * step / 2f
        val cy = height - dp(4f)
        val mid = physics.position + w / 2f
        val best = bestIndex()
        for (i in 0 until n) {
            val near = (1f - abs(xs[i] + ws[i] / 2f - mid) / (w / 3f)).coerceIn(0f, 1f)
            if (i == best) { fill.color = ColorMath.withAlpha(c.accent, (0x66 + 0x99 * near).toInt()); canvas.drawCircle(cx + i * step, cy, r * 1.4f, fill) }
            else { fill.color = ColorMath.withAlpha(c.text, (0x33 + 0x77 * near).toInt()); canvas.drawCircle(cx + i * step, cy, r, fill) }
        }
    }

    private fun drawEmoji(canvas: Canvas, text: String, cx: Float, cy: Float, color: Int) {
        paint.color = color
        paint.typeface = Fonts.regular(context)
        paint.textSkewX = 0f
        paint.textSize = height * 0.52f
        val m = paint.fontMetrics
        canvas.drawText(text, cx, cy - (m.ascent + m.descent) / 2f, paint)
    }

    /** "Listening" with three dots that pulse one after the other, and the flat bars of what the microphone hears. */
    private fun drawVoice(canvas: Canvas, c: KeyboardColors, x0: Float, w: Float) {
        val h = height.toFloat()
        paint.color = c.text
        style(false, false)
        paint.textAlign = Paint.Align.LEFT
        val m = paint.fontMetrics
        val baseline = h / 2f - (m.ascent + m.descent) / 2f
        val tx = x0 + PAD * 0.3f
        val tw = paint.measureText(voiceLabel)
        canvas.drawText(voiceLabel, tx, baseline, paint)
        paint.textAlign = Paint.Align.CENTER
        val r = h * 0.032f
        val dotsX = tx + tw + r * 3f
        for (i in 0 until 3) {
            val t = ((voicePhase - i * 0.18f) % 1f + 1f) % 1f
            val a = 0.25f + 0.75f * (0.5f + 0.5f * sin(2.0 * PI * t).toFloat())
            fill.color = ColorMath.withAlpha(c.text, (a * 255f).toInt())
            canvas.drawCircle(dotsX + i * r * 4f, baseline - r, r, fill)
        }
        // The waveform in the room that is left, centred in it: square-ended bars, a square dot where there is silence.
        val left = dotsX + 2 * r * 4f + r * 3f + PAD * 0.5f
        val right = x0 + w - PAD * 0.5f
        val bar = h * 0.06f; val step = bar * 2f
        val n = minOf(LEVELS, ((right - left) / step).toInt())
        if (n < 4) return
        val start = (left + right) / 2f - n * step / 2f + (step - bar) / 2f
        for (i in 0 until n) {
            val v = levels[LEVELS - n + i]
            val heard = if (v > HEARD) v else 0f
            val bh = bar + heard * h * 0.62f
            val older = 0.4f + 0.6f * (i + 1) / n
            fill.color = ColorMath.withAlpha(c.accent, ((if (heard > 0f) 1f else 0.5f) * older * 255f).toInt())
            canvas.drawRect(start + i * step, h / 2f - bh / 2f, start + i * step + bar, h / 2f + bh / 2f, fill)
        }
    }

    private fun shown(s: Slot) = when { s.undo -> "↶ ${s.text}"; s.otp -> "🔑 ${s.text}"; s.translated -> "→ ${s.text}"; s.literal -> "“${s.text}”"; s.phrase -> s.text + " …"; else -> s.text }

    private fun style(bold: Boolean, italic: Boolean) {
        paint.textSize = height * 0.38f
        paint.typeface = if (bold) Fonts.semibold(context) else if (italic) Fonts.light(context) else Fonts.regular(context)
        paint.textSkewX = if (italic) -0.18f else 0f
    }

    private fun highlight(canvas: Canvas, c: KeyboardColors, left: Float, right: Float) {
        fill.color = ColorMath.withAlpha(c.text, 0x22)
        canvas.drawRect(left, 0f, right, height.toFloat(), fill)
    }

    private fun drawText(
        canvas: Canvas,
        text: String,
        cx: Float,
        cy: Float,
        maxW: Float,
        color: Int,
        bold: Boolean,
        italic: Boolean,
        preserveWholeText: Boolean = false,
    ) {
        paint.color = color
        style(bold, italic)
        val full = paint.measureText(text)
        if (full > maxW && maxW > 0f) {
            // Candidate geometry normally reserves the full natural width. This is a last-resort fit for a single
            // exceptionally long candidate that is wider than the entire suggestion viewport.
            paint.textSize = if (preserveWholeText) paint.textSize * maxW / full
                else maxOf(paint.textSize * maxW / full, height * 0.38f * MIN_SCALE)
        }
        val visibleText = if (preserveWholeText) text
            else TextUtils.ellipsize(text, TextPaint(paint), maxW, TextUtils.TruncateAt.END).toString()
        val m = paint.fontMetrics
        canvas.drawText(visibleText, cx, cy - (m.ascent + m.descent) / 2f, paint)
        paint.textSkewX = 0f
    }

    // --- touch ----------------------------------------------------------------------------------------------------------

    private fun indexAt(x: Float): Int {
        val bw = buttonWidth()
        if (micShown() && x < bw) return MIC
        if (menuShown() && x >= menuLeft() && x < menuLeft() + bw) return LEFT
        if (quick != null && x > width - bw) return QUICK
        val lw = leftWidth()
        val w = middleWidth()

        // There is no valid hit target if the middle has no usable width.
        if (w <= 0f) return NONE

        if (toolsOpen && status == null) {
            val toolCount = tools.size
            if (toolCount == 0) return NONE
            return ((x - lw) / (w / toolCount)).toInt().coerceIn(0, toolCount - 1)
        }

        if (items.isEmpty()) return NONE

        layoutStrip()

        // Match drawStrip(): do not index geometry until the layout has one entry per item.
        if (xs.size != items.size || ws.size != items.size) return NONE

        val at = x - lw + physics.position
        return items.indices.firstOrNull { at >= xs[it] && at < xs[it] + ws[it] } ?: NONE
    }

    private fun held() {
        if (pressedIndex < 0 || dragging || toolsOpen || status != null || voiceActive) return
        val s = items.getOrNull(pressedIndex)?.slot ?: return
        heldFired = true
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        listener?.onSlotLong(s)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        // The compass replaces the entire bar. Consume touches rather than allowing invisible suggestions or buttons to activate.
        if (cursorCompassEnabled && cursorCompassActive) {
            if (e.actionMasked == MotionEvent.ACTION_DOWN) ignoreTouchesUntilUp = true
            if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) ignoreTouchesUntilUp = false
            return true
        }
        // If the compass appeared during a bar gesture, ignore the remainder of that touch sequence after it disappears.
        if (ignoreTouchesUntilUp) {
            if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) ignoreTouchesUntilUp = false
            return true
        }
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // A finger on a strip that is still moving stops it where it is.
                caught = flying
                removeCallbacks(flingStep); flying = false; physics.grab()
                tracker?.recycle(); tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                fingerDown = true; downTime = e.eventTime
                pressedIndex = if (collapsed) NONE else indexAt(e.x); downX = e.x; lastX = e.x; downY = e.y; dragging = false; heldFired = false
                removeCallbacks(hold); if (pressedIndex >= 0) postDelayed(hold, 450)
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(e)
                val dy = e.y - downY
                // A slide down folds the bar to a thin handle, a slide up brings it back.
                if (!dragging && abs(dy) > slop * 3 && abs(dy) > abs(e.x - downX)) {
                    removeCallbacks(hold); pressedIndex = NONE; dragging = true
                    collapse(dy > 0); return true
                }
                if (collapsed) return true
                if (scrollable() && (dragging || (pressedIndex >= 0 && abs(e.x - downX) > slop))) {
                    // The finger slides the strip; the buttons at the ends do not move. The strip starts from where the finger is, not from where it went down.
                    removeCallbacks(hold)
                    if (!dragging) { dragging = true; pressedIndex = NONE; lastX = e.x }
                    physics.drag(e.x - lastX, (e.eventTime - downTime).toFloat())
                    lastX = e.x
                    invalidate()
                } else if (indexAt(e.x) != pressedIndex) { removeCallbacks(hold); pressedIndex = NONE; invalidate() }
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(hold)
                fingerDown = false
                if (collapsed) { if (!dragging) collapse(false); dragging = false; return true }
                val i = indexAt(e.x)
                if (dragging && scrollable()) {
                    // Let go: the strip goes on at the speed of the finger, and the notch may catch it.
                    tracker?.let { it.addMovement(e); it.computeCurrentVelocity(1000, StripPhysics.MAX_FLING) }
                    physics.release(tracker?.xVelocity ?: 0f)
                    startFling()
                } else if (!dragging && !heldFired && i == pressedIndex) when {
                    i == MIC -> listener?.onTool(Tool.MIC)
                    i == LEFT -> toggleTools()
                    i == QUICK -> quick?.let { listener?.onTool(it) }
                    voiceActive || status != null -> listener?.onStatusTap()
                    toolsOpen -> listener?.onTool(tools[i])
                    else -> if (!caught) items.getOrNull(i)?.slot?.let { listener?.onSlot(it) }
                }
                tracker?.recycle(); tracker = null
                pressedIndex = NONE; invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(hold)
                fingerDown = false
                if (dragging && scrollable()) { physics.release(0f); startFling() }
                tracker?.recycle(); tracker = null
                pressedIndex = NONE; invalidate()
            }
        }
        return true
    }
    private val PAD get() = dp(12f)

    private companion object {
        const val NONE = -9; const val LEFT = -1; const val QUICK = -2; const val MIC = -3
        const val MIN_SUGGESTION_CELL_DP = 72f
        const val FIVE_SUGGESTIONS_MIN_DP = 360f
        const val SEVEN_SUGGESTIONS_MIN_DP = 504f
        const val MIN_SCALE = 0.55f; const val FADE_MS = 140L
        const val INTRO_MS = 320L; const val INTRO_DELAY_MS = 140L
        const val LEVELS = 30; const val HEARD = 0.14f
        const val COMPASS_TRANSITION_MS = 230L
        const val COMPASS_NEEDLE_MS = 180L
        const val COMPASS_COORDINATES_MS = 170L
        const val COMPASS_PULSE_MS = 360L
        const val COMPASS_TAPE_DEGREES = 120f
        const val COMPASS_TAPE_TICK_DEGREES = 5
    }
}
