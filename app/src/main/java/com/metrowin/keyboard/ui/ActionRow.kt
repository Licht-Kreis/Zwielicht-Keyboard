package com.metrowin.keyboard.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import com.metrowin.keyboard.R
import com.metrowin.keyboard.theme.KeyboardColors
import kotlin.math.roundToInt

/** Editing actions above the keys. The row scrolls rather than shrinking its touch targets on narrow screens. */
class ActionRow(context: Context) : HorizontalScrollView(context) {
    var onAction: ((String) -> Unit)? = null
    private val buttons = ArrayList<IconButton>()
    private val content = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
    }

    private var targetShown = false
    private var visibilityAnimator: ValueAnimator? = null

    init {
        isHorizontalScrollBarEnabled = false
        isHorizontalFadingEdgeEnabled = true
        setFadingEdgeLength(dp(12f).roundToInt())
        isFillViewport = true
        overScrollMode = View.OVER_SCROLL_NEVER
        addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
        for ((id, icon, label) in listOf(
            Triple("undo", Icon.UNDO, R.string.ed_undo),
            Triple("redo", Icon.REDO, R.string.ed_redo),
            Triple("selectAll", Icon.SELECT_ALL, R.string.ed_select_all),
            Triple("cut", Icon.CUT, R.string.ed_cut),
            Triple("copy", Icon.COPY, R.string.ed_copy),
            Triple("paste", Icon.PASTE, R.string.ed_paste),
            Triple("edit", Icon.EDIT, R.string.st_edit)
        )) {
            val b = IconButton(context, icon)
            b.contentDescription = context.getString(label)
            b.tooltipText = b.contentDescription
            val fire: () -> Unit = { onAction?.invoke(id) }
            b.onClick = fire
            b.setOnClickListener { fire() }
            buttons += b
            content.addView(b, LinearLayout.LayoutParams(dp(MIN_BUTTON_WIDTH_DP).roundToInt(), ViewGroup.LayoutParams.MATCH_PARENT))
        }
    }

    /**
     * The seven buttons use the available width on larger displays, up to a comfortable cap.
     * On narrower screens they retain their minimum touch width and the row scrolls horizontally.
     * fillViewport plus centered gravity keeps the group centered when it fits.
     */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || buttons.isEmpty()) return

        val viewport = (w - paddingLeft - paddingRight).coerceAtLeast(0)
        val width = (viewport / buttons.size.toFloat())
            .coerceIn(dp(MIN_BUTTON_WIDTH_DP), dp(MAX_BUTTON_WIDTH_DP))
            .roundToInt()

        buttons.forEach { button ->
            val params = button.layoutParams as? LinearLayout.LayoutParams ?: return@forEach
            if (params.width != width) {
                params.width = width
                button.layoutParams = params
            }
        }

        val contentWidth = maxOf(viewport, width * buttons.size)
        val contentParams = content.layoutParams ?: return
        if (contentParams.width != contentWidth) {
            contentParams.width = contentWidth
            content.layoutParams = contentParams
        }
        if (contentWidth <= viewport) scrollTo(0, 0)
    }

    /**
     * Slides the row in/out using only visual properties. Its measured height stays constant while
     * animating, avoiding frame-by-frame IME window resizing and the resulting jitter in the app
     * above the keyboard. Lifecycle transitions can disable the animation altogether.
     */
    fun setShown(shown: Boolean, animate: Boolean = true) {
        if (targetShown == shown &&
            (visibilityAnimator != null || (shown && visibility == View.VISIBLE && alpha >= 0.999f && translationY == 0f) ||
                (!shown && visibility == View.GONE))) return

        targetShown = shown
        visibilityAnimator?.cancel()
        visibilityAnimator = null

        val height = (layoutParams?.height?.takeIf { it > 0 } ?: dp(48f).roundToInt()).toFloat()

        // Do not animate while the IME window itself is being attached, shown, or hidden.
        if (!animate || !isAttachedToWindow || windowVisibility != View.VISIBLE) {
            applyFinalState(shown)
            return
        }

        val wasVisible = visibility == View.VISIBLE
        val startTranslation = if (wasVisible) translationY else height
        val startAlpha = if (wasVisible) alpha else 0f
        val endTranslation = if (shown) 0f else height
        val endAlpha = if (shown) 1f else 0f

        if (shown) {
            visibility = View.VISIBLE
            if (!wasVisible) {
                translationY = height
                alpha = 0f
            }
        }

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (shown) 190L else 165L
            interpolator = if (shown) DecelerateInterpolator(1.5f) else AccelerateInterpolator(1.2f)
            addUpdateListener { value ->
                val fraction = value.animatedValue as Float
                translationY = startTranslation + (endTranslation - startTranslation) * fraction
                alpha = startAlpha + (endAlpha - startAlpha) * fraction
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled || targetShown != shown) return
                    applyFinalState(shown)
                    visibilityAnimator = null
                }
            })
        }
        visibilityAnimator = animator
        animator.start()
    }

    private fun applyFinalState(shown: Boolean) {
        visibility = if (shown) View.VISIBLE else View.GONE
        translationY = 0f
        alpha = if (shown) 1f else 0f
    }

    override fun onDetachedFromWindow() {
        visibilityAnimator?.cancel()
        visibilityAnimator = null
        applyFinalState(targetShown)
        super.onDetachedFromWindow()
    }

    fun setColors(c: KeyboardColors) {
        background = c.surface(c.stripTint)
        content.setBackgroundColor(0)
        buttons.forEach { it.colors = c; it.invalidate() }
    }

    private fun dp(value: Float) = value * resources.displayMetrics.density

    private companion object {
        const val MIN_BUTTON_WIDTH_DP = 48f
        const val MAX_BUTTON_WIDTH_DP = 64f
    }
}
