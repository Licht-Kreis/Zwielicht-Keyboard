package com.metrowin.keyboard

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.metrowin.keyboard.layout.Key
import com.metrowin.keyboard.layout.KeyType
import com.metrowin.keyboard.layout.KeyboardBuilder
import com.metrowin.keyboard.layout.KeyboardPage
import com.metrowin.keyboard.ui.KeyboardListener
import com.metrowin.keyboard.ui.KeyboardView
import com.metrowin.keyboard.ui.StickGeometry
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration
import java.util.concurrent.TimeUnit

/** The precision pointing stick on the keyboard: it takes the touch from the keys around it, moves the cursor both ways, and replaces the space bar for it. */
@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PointerStickTest {
    @Before
    fun configureChoreographer() {
        // Keep Choreographer from advancing the clock on every self-posted frame.
        // The pause() helper below advances time in explicit frame-sized increments.
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        ShadowChoreographer.setPaused(true)
    }

    private class Spy : KeyboardListener {
        val texts = ArrayList<String>(); val functions = ArrayList<KeyType>()
        val selectionModes = mutableListOf<Boolean>()
        override fun onStickSelection(on: Boolean) { selectionModes += on }
        val actions = mutableListOf<Triple<Int, Int, Boolean>>()
        override fun onStickAction(dx: Int, dy: Int, select: Boolean) { actions += Triple(dx, dy, select) }
        var pull: Pair<Float, Float>? = null
        override fun onStickPull(nx: Float, ny: Float) { pull = nx to ny }
        var dx = 0; var dy = 0; var engaged = ArrayList<Boolean>(); var pulses = 0; var maxPulse = 0f; var spaceSteps = 0
        override fun onPress(key: Key) {}
        override fun onText(key: Key, text: String) { texts += text }
        override fun onFunction(key: Key, repeat: Boolean) { functions += key.type }
        override fun onPopupText(text: String) {}
        override fun onSwipe(path: List<com.metrowin.keyboard.engine.SwipePoint>) {}
        override fun onCursorMove(steps: Int) { spaceSteps += steps }
        override fun onShiftLongPress() {}
        override fun onStickMove(dx: Int, dy: Int, select: Boolean) { this.dx += dx; this.dy += dy }
        override fun onStickEngaged(on: Boolean) { engaged += on }
        override fun onPulse(strength: Float, ms: Int) { pulses++; maxPulse = maxOf(maxPulse, strength) }
    }

    private fun setup(layoutId: String = "en"): Triple<KeyboardView, Spy, KeyboardPage> {
        val app = ApplicationProvider.getApplicationContext<KeyboardApp>()
        val activity = org.robolectric.Robolectric.buildActivity(androidx.appcompat.app.AppCompatActivity::class.java).setup().get()
        val view = KeyboardView(activity)
        activity.setContentView(view, android.view.ViewGroup.LayoutParams(1080, android.view.ViewGroup.LayoutParams.WRAP_CONTENT))
        val spy = Spy(); view.listener = spy
        val page = KeyboardBuilder.letters(app.layouts.get(layoutId)!!, false, true, false)
        view.setPage(page)
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.AT_MOST))
        view.layout(0, 0, 1080, view.measuredHeight)
        view.setPage(page)
        return Triple(view, spy, page)
    }

    @Test fun tappingDuringATileEntranceTypesOnceAndTheLightingFades() {
        val (v, spy, page) = setup()
        val app = ApplicationProvider.getApplicationContext<KeyboardApp>()
        v.setColors(com.metrowin.keyboard.theme.KeyboardTheme.resolve(app, app.prefs, true, null, 0))
        v.setKeyLighting(com.metrowin.keyboard.ui.KeyLighting(ripple = true, glow = true))
        val key = page.keys.first { it.type == KeyType.CHAR }
        fun snapshot(): android.graphics.Bitmap {
            val bitmap = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bitmap))
            return bitmap
        }
        val resting = snapshot()
        v.startTiles(280)
        val entering = snapshot()
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) assertFalse(entering.sameAs(resting))
        touch(v, MotionEvent.ACTION_DOWN, key.centerX, key.centerY)
        touch(v, MotionEvent.ACTION_UP, key.centerX, key.centerY)
        assertEquals(listOf(key.label), spy.texts)
        assertEquals(1f, v.alpha, 0f)
        assertEquals(0f, v.rotationY, 0f)
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) assertFalse(snapshot().sameAs(resting))
        pause(550)
        assertTrue(snapshot().sameAs(resting))
    }

    @Test fun slideLeavesAccessibilityTargetsFixedAndFirstTapSettlesEveryKey() {
        val (view, spy, page) = setup()
        val app = ApplicationProvider.getApplicationContext<KeyboardApp>()
        view.setColors(com.metrowin.keyboard.theme.KeyboardTheme.resolve(app, app.prefs, true, null, 0))
        view.setStick(true, false, 0)
        view.setCursorCompassEnabled(true)
        val index = page.keys.indexOfFirst { it.type == KeyType.CHAR }
        val key = page.keys[index]
        fun bounds(id: Int): android.graphics.Rect {
            val node = view.accessibilityNodeProvider!!.createAccessibilityNodeInfo(id)!!
            return android.graphics.Rect().also { node.getBoundsInScreen(it) }
        }
        fun snapshot(): android.graphics.Bitmap {
            val image = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(image))
            return image
        }
        val resting = snapshot()
        val keyBounds = bounds(index)
        val stickBounds = bounds(0x10000)
        assertFalse(keyBounds.isEmpty)
        assertFalse(stickBounds.isEmpty)
        view.startTiles(280, KeyEntrance.SLIDE)
        val entering = snapshot()
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) assertFalse(entering.sameAs(resting))
        assertEquals(keyBounds, bounds(index))
        assertEquals(stickBounds, bounds(0x10000))
        touch(view, MotionEvent.ACTION_DOWN, key.centerX, key.centerY)
        touch(view, MotionEvent.ACTION_UP, key.centerX, key.centerY)
        assertEquals(listOf(key.label), spy.texts)
        assertTrue(snapshot().sameAs(resting))
        view.startTiles(280, KeyEntrance.SLIDE)
        snapshot()
        pause(320)
        assertTrue(snapshot().sameAs(resting))
    }

    @Test fun wholeSlideMovesTheStripWithTheKeysAndAcceptsAnEarlyTap() {
        val (view, spy, page) = setup()
        val app = ApplicationProvider.getApplicationContext<KeyboardApp>()
        val colors = com.metrowin.keyboard.theme.KeyboardTheme.resolve(app, app.prefs, true, null, 0)
        view.setColors(colors)
        (view.parent as android.view.ViewGroup).removeView(view)
        val panel = com.metrowin.keyboard.ui.KeyboardPanel(view.context)
        panel.setBackgroundColor(colors.background)
        val strip = View(view.context).apply { setBackgroundColor(android.graphics.Color.MAGENTA) }
        panel.addView(strip, 1080, 32)
        panel.addView(view, 1080, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        panel.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST))
        panel.layout(0, 0, 1080, panel.measuredHeight)
        fun snapshot(): android.graphics.Bitmap {
            val image = android.graphics.Bitmap.createBitmap(panel.width, panel.height, android.graphics.Bitmap.Config.ARGB_8888)
            panel.draw(android.graphics.Canvas(image))
            return image
        }
        val resting = snapshot()
        val key = page.keys.first { it.type == KeyType.CHAR }
        panel.slideUp(280)
        snapshot()
        SystemClock.sleep(90)
        val moving = snapshot()
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            val dy = (0 until panel.height).first { moving.getPixel(8, it) == android.graphics.Color.MAGENTA }
            assertTrue(dy > 0)
            val x = (key.left + 4).toInt()
            val y = view.top + key.centerY.toInt()
            assertEquals(resting.getPixel(x, y), moving.getPixel(x, y + dy))
        }
        val now = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val e = MotionEvent.obtain(now, now, action, key.centerX, view.top + key.centerY, 0)
            try { assertTrue(panel.dispatchTouchEvent(e)) } finally { e.recycle() }
        }
        assertEquals(listOf(key.label), spy.texts)
        assertTrue(snapshot().sameAs(resting))
        panel.slideUp(190)
        snapshot()
        SystemClock.sleep(200)
        assertTrue(snapshot().sameAs(resting))
        panel.slideUp(280)
        panel.finishSlide()
        assertTrue(snapshot().sameAs(resting))
    }

    private fun touch(v: KeyboardView, action: Int, x: Float, y: Float) {
        val t = SystemClock.uptimeMillis()
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, action, x, y, 0))
    }

    /** Advance virtual time one frame at a time so a self-rescheduling animation stays bounded. */
    private fun pause(ms: Long) {
        val mainLooper = shadowOf(Looper.getMainLooper())
        var remaining = ms
        while (remaining > 0L) {
            val frameStep = minOf(16L, remaining)
            mainLooper.idleFor(frameStep, TimeUnit.MILLISECONDS)
            remaining -= frameStep
        }
    }

    private fun anchor(page: KeyboardPage, right: Boolean = false) = StickGeometry.anchor(page.rows, right)!!

    @Test fun aThumbOnTheStickTakesTheTouchFromTheKeysAroundIt() {
        val (v, spy, page) = setup(); v.setStick(true, false, 0)
        val (x, y) = anchor(page)
        touch(v, MotionEvent.ACTION_DOWN, x, y); pause(50); touch(v, MotionEvent.ACTION_UP, x, y)
        assertEquals(listOf(true, false), spy.engaged)
        assertTrue("no key was typed: ${spy.texts} ${spy.functions}", spy.texts.isEmpty() && spy.functions.isEmpty())
    }

    @Test fun withoutTheStickTheSamePlaceIsKeys() {
        val (v, spy, page) = setup(); v.setStick(false, false, 0)
        val (x, y) = anchor(page)
        touch(v, MotionEvent.ACTION_DOWN, x, y); touch(v, MotionEvent.ACTION_UP, x, y)
        assertTrue(spy.engaged.isEmpty())
        assertTrue(spy.texts.isNotEmpty() || spy.functions.isNotEmpty())
    }

    @Test fun pullingSidewaysMovesTheCursorThatWayAndHarderPullsMoveItFaster() {
        fun run(pull: Float): Int {
            val (v, spy, page) = setup(); v.setStick(true, false, 0)
            val (x, y) = anchor(page)
            touch(v, MotionEvent.ACTION_DOWN, x, y)
            touch(v, MotionEvent.ACTION_MOVE, x + pull, y)
            pause(1000)
            touch(v, MotionEvent.ACTION_UP, x + pull, y)
            assertEquals("straight pull, no lines", 0, spy.dy)
            return spy.dx
        }
        val gentle = run(14f); val hard = run(60f); val left = run(-60f)
        assertTrue("gentle $gentle", gentle in 1..8)
        assertTrue("hard $hard", hard > gentle * 3)
        assertEquals("the same pull the other way", -hard.toFloat(), left.toFloat(), hard / 4f + 2f)
    }

    @Test fun pullingUpAndDownMovesTheCursorByLines() {
        val (v, spy, page) = setup(); v.setStick(true, false, 0)
        val (x, y) = anchor(page)
        touch(v, MotionEvent.ACTION_DOWN, x, y); touch(v, MotionEvent.ACTION_MOVE, x, y - 60f); pause(1000)
        assertTrue("up: ${spy.dy}", spy.dy < -3); assertEquals(0, spy.dx)
        touch(v, MotionEvent.ACTION_MOVE, x, y + 60f); pause(1000)
        touch(v, MotionEvent.ACTION_UP, x, y + 60f)
        assertTrue("and down again: ${spy.dy}", spy.dy > -3)
    }

    @Test fun theVibrationIsStrongerTheHarderThePull() {
        fun peak(pull: Float): Float {
            val (v, spy, page) = setup(); v.setStick(true, false, 0)
            val (x, y) = anchor(page)
            touch(v, MotionEvent.ACTION_DOWN, x, y); spy.maxPulse = 0f
            touch(v, MotionEvent.ACTION_MOVE, x + pull, y); pause(600)
            touch(v, MotionEvent.ACTION_UP, x + pull, y)
            return spy.maxPulse
        }
        val light = peak(16f); val full = peak(70f)
        assertTrue("light $light full $full", full > light + 0.3f)
        assertTrue(full > 0.9f)
    }

    @Test fun letGoTheCursorStopsAndNothingElseFires() {
        val (v, spy, page) = setup(); v.setStick(true, false, 0)
        val (x, y) = anchor(page)
        touch(v, MotionEvent.ACTION_DOWN, x, y); touch(v, MotionEvent.ACTION_MOVE, x + 60f, y); pause(300)
        touch(v, MotionEvent.ACTION_UP, x + 60f, y)
        val at = spy.dx; val pulses = spy.pulses
        pause(1000)
        assertEquals(at, spy.dx); assertEquals(pulses, spy.pulses)
    }

    @Test fun onTheRightTheStickIsBesideBackspaceAndEnter() {
        val (v, spy, page) = setup(); v.setStick(true, true, 0)
        val (lx, _) = anchor(page, false); val (rx, ry) = anchor(page, true)
        assertTrue(rx > lx)
        // The left corner is now keys again, the right one is the stick.
        touch(v, MotionEvent.ACTION_DOWN, lx, ry); touch(v, MotionEvent.ACTION_UP, lx, ry)
        assertTrue(spy.engaged.isEmpty())
        touch(v, MotionEvent.ACTION_DOWN, rx, ry); touch(v, MotionEvent.ACTION_UP, rx, ry)
        assertEquals(listOf(true, false), spy.engaged)
    }

    @Test fun withTheStickTheSpaceBarDoesNotMoveTheCursorAndWithoutItDoes() {
        fun slide(stick: Boolean): Int {
            val (v, spy, page) = setup(); v.setBehavior(true, 300, false, true, true); v.setStick(stick, false, 0)
            val space = page.keys.first { it.type == KeyType.SPACE }
            touch(v, MotionEvent.ACTION_DOWN, space.centerX, space.centerY)
            pause(150)
            for (i in 1..6) { touch(v, MotionEvent.ACTION_MOVE, space.centerX + i * 40f, space.centerY); pause(20) }
            touch(v, MotionEvent.ACTION_UP, space.centerX + 240f, space.centerY)
            return spy.spaceSteps
        }
        assertEquals(0, slide(true))
        assertTrue("without the stick the space bar moves it: ${slide(false)}", slide(false) != 0)
    }

    @Test fun aPageWithoutABottomRowHasNoStick() {
        val app = ApplicationProvider.getApplicationContext<KeyboardApp>()
        val (v, spy, _) = setup(); v.setStick(true, false, 0)
        val pad = KeyboardBuilder.numbers(false)
        v.setPage(pad)
        v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.AT_MOST))
        v.layout(0, 0, 1080, v.measuredHeight)
        assertNull(StickGeometry.anchor(pad.rows, false))
        touch(v, MotionEvent.ACTION_DOWN, 200f, 200f); touch(v, MotionEvent.ACTION_UP, 200f, 200f)
        assertTrue(spy.engaged.isEmpty())
        assertNotNull(app)
    }

    @Test fun compassReceivesTheContinuousPullBeforeTheFirstCursorStep() {
        val (v, spy, page) = setup()
        v.setStick(true, false, 0)
        v.setCursorCompassEnabled(true)
        val (x, y) = anchor(page)
        val radius = 50f * v.resources.displayMetrics.density
        touch(v, MotionEvent.ACTION_DOWN, x, y)
        touch(v, MotionEvent.ACTION_MOVE, x + radius * 0.25f, y - radius * 0.8f)
        val pull = requireNotNull(spy.pull)
        assertEquals(0.25f, pull.first, 0.001f)
        assertEquals(-0.8f, pull.second, 0.001f)
        assertEquals(0, spy.dx)
        assertEquals(0, spy.dy)
        touch(v, MotionEvent.ACTION_CANCEL, x, y)
        assertEquals(listOf(true, false), spy.engaged)
    }

    @Test fun disabledCompassKeepsVisualUpdatesOutOfCursorMovement() {
        val (v, spy, page) = setup()
        v.setStick(true, false, 0)
        val (x, y) = anchor(page)
        touch(v, MotionEvent.ACTION_DOWN, x, y)
        touch(v, MotionEvent.ACTION_MOVE, x + 60f, y)
        pause(300)
        touch(v, MotionEvent.ACTION_UP, x + 60f, y)
        assertNull(spy.pull)
        assertTrue(spy.dx > 0)
    }

    @Test fun secondFingerSelectsWithoutTypingEvenOverBackspace() {
        for (stickFirstUp in listOf(false, true)) {
            val (v, spy, page) = setup()
            v.setStick(true, false, 0)
            v.setCursorCompassEnabled(true)
            val (x, y) = anchor(page)
            val key = page.keys.first { it.type == KeyType.BACKSPACE }
            fun pair(action: Int, index: Int) {
                val t = SystemClock.uptimeMillis()
                val ids = Array(2) { i -> MotionEvent.PointerProperties().apply { id = i } }
                val coords = Array(2) { i -> MotionEvent.PointerCoords().also {
                    it.x = if (i == 0) x else key.centerX
                    it.y = if (i == 0) y else key.centerY
                } }
                val event = MotionEvent.obtain(t, t, action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                    2, ids, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
                try { v.onTouchEvent(event) } finally { event.recycle() }
            }
            touch(v, MotionEvent.ACTION_DOWN, x, y)
            pair(MotionEvent.ACTION_POINTER_DOWN, 1)
            assertEquals(listOf(true), spy.selectionModes)
            pair(MotionEvent.ACTION_POINTER_UP, if (stickFirstUp) 0 else 1)
            if (!stickFirstUp) assertEquals(listOf(true, false), spy.selectionModes)
            val last = MotionEvent.obtain(0L, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, 1,
                arrayOf(MotionEvent.PointerProperties().apply { id = if (stickFirstUp) 1 else 0 }),
                arrayOf(MotionEvent.PointerCoords()), 0, 0, 1f, 1f, 0, 0, 0, 0)
            try { v.onTouchEvent(last) } finally { last.recycle() }
            assertEquals(listOf(true, false), spy.engaged)
            assertTrue(spy.functions.isEmpty() && spy.texts.isEmpty())
        }
    }

    @Test fun accessibleStickCommandsRequireAnEnabledCompassAndPresentStick() {
        val (v, spy, _) = setup()
        v.setStick(true, false, 0)
        assertFalse(v.performStickAction(R.id.compass_move_left))
        v.setCursorCompassEnabled(true)
        assertTrue(v.performStickAction(R.id.compass_move_left))
        assertTrue(v.performStickAction(R.id.compass_select_down))
        assertEquals(listOf(Triple(-1, 0, false), Triple(0, 1, true)), spy.actions)
        assertFalse(v.performStickAction(-1))
        v.setStick(false, false, 0)
        assertFalse(v.performStickAction(R.id.compass_move_right))
    }

    @Test fun returningToCentreThenPullingAgainRestartsTheCursor() {
        val (v, spy, page) = setup()
        v.setStick(true, false, 0)
        v.setCursorCompassEnabled(true)
        val (x, y) = anchor(page)
        val radius = 50f * v.resources.displayMetrics.density
        touch(v, MotionEvent.ACTION_DOWN, x, y)
        touch(v, MotionEvent.ACTION_MOVE, x + radius, y)
        pause(300)
        touch(v, MotionEvent.ACTION_MOVE, x, y)
        pause(500)
        val atRest = spy.dx
        assertTrue(atRest > 0)
        pause(500)
        assertEquals(atRest, spy.dx)
        touch(v, MotionEvent.ACTION_MOVE, x - radius, y)
        pause(300)
        assertTrue(spy.dx < atRest)
        touch(v, MotionEvent.ACTION_UP, x, y)
    }
}
