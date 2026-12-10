package com.auralis.music.ui.components

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import com.auralis.music.R

/** Start Compose's entrance when the native launch cover has actually gone away. */
val LocalLaunchContentVisible = androidx.compose.runtime.staticCompositionLocalOf { true }

/** Keeps the mascot visible over the first expensive app frame, then hands off cleanly. */
internal class LaunchLogoView(
    context: Context,
    private val onDrawingComplete: (() -> Unit)? = null,
    private val animationScale: () -> Float = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) 0f
        else runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
    },
    private val onRemoved: () -> Unit
) : FrameLayout(context) {
    private val icon = ImageView(context).apply {
        setImageResource(R.drawable.launch_mark)
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
    private var requested = false
    private var started = false
    private var finished = false
    private var detached = false
    private var fading = false
    private var contentReady = onDrawingComplete == null
    private var scale = 1f
    private var completedAt = 0L
    private var cancelStartFrame: (() -> Unit)? = null
    private var markAnimation: ValueAnimator? = null
    private val removeOverlay = Runnable { (parent as? ViewGroup)?.removeView(this) }
    private val finishDrawing = Runnable { completeDrawing() }
    private val fadeOverlay = Runnable { fadeIfReady() }
    private val startDrawing = Runnable {
        if (!started && !detached && isAttachedToWindow && isShown) {
            started = true
            scale = animationScale().let { if (it.isFinite()) it.coerceAtLeast(0f) else 1f }
            if (scale == 0f) {
                icon.setImageResource(R.drawable.launch_mark_complete)
                icon.alpha = 1f
                icon.scaleX = 1f
                icon.scaleY = 1f
                // Reduced motion still presents the complete mascot immediately.
                postDelayed(finishDrawing, 160L)
            } else {
                icon.alpha = 0.88f
                icon.scaleX = 0.94f
                icon.scaleY = 0.94f
                val duration = (850L * scale.coerceAtLeast(0.01f)).toLong()
                markAnimation = ValueAnimator.ofFloat(0f, 1f).apply {
                    this.duration = duration
                    interpolator = DecelerateInterpolator()
                    addUpdateListener { animator ->
                        val progress = animator.animatedValue as Float
                        icon.alpha = 0.88f + (0.12f * progress)
                        val size = 0.94f + (0.06f * progress)
                        icon.scaleX = size
                        icon.scaleY = size
                    }
                    addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            completeDrawing()
                        }
                    })
                    start()
                }
                // A missing animator callback must still reveal the finished mascot.
                postDelayed(finishDrawing, duration + 1_000L)
            }
        }
    }

    init {
        setBackgroundColor(context.getColor(R.color.launch_background))
        isClickable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        val side = (288f * resources.displayMetrics.density).toInt()
        addView(icon, LayoutParams(side, side, Gravity.CENTER))
    }

    fun reveal() {
        requested = true
        scheduleDrawing()
    }

    private fun scheduleDrawing() {
        if (!requested || started || detached || !isAttachedToWindow || !isShown || cancelStartFrame != null) return
        cancelStartFrame = afterLaunchFrame {
            cancelStartFrame = null
            postOnAnimation(startDrawing)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        scheduleDrawing()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) scheduleDrawing()
    }

    private fun completeDrawing() {
        if (finished || detached) return
        finished = true
        removeCallbacks(finishDrawing)
        markAnimation?.removeAllUpdateListeners()
        markAnimation?.removeAllListeners()
        markAnimation?.cancel()
        markAnimation = null
        icon.setImageResource(R.drawable.launch_mark_complete)
        icon.alpha = 1f
        icon.scaleX = 1f
        icon.scaleY = 1f
        completedAt = SystemClock.uptimeMillis()
        onDrawingComplete?.invoke()
        fadeIfReady()
    }

    /** Called only after the actual app UI has rendered its first frame. */
    fun contentReady() {
        contentReady = true
        fadeIfReady()
    }

    private fun fadeIfReady() {
        if (!finished || !contentReady || fading || detached) return
        val hold = completedAt + 100L - SystemClock.uptimeMillis()
        if (hold > 0L) {
            removeCallbacks(fadeOverlay)
            postDelayed(fadeOverlay, hold)
            return
        }
        fading = true
        if (scale == 0f) {
            removeOverlay.run()
        } else {
            // Keep the backdrop opaque until removal, so Home cannot flash behind the mascot.
            icon.animate().alpha(0f).setDuration(160L * scale.coerceAtLeast(1f)).withEndAction(removeOverlay).start()
            postDelayed(removeOverlay, (160L * scale.coerceAtLeast(1f)).toLong() + 500L)
        }
    }

    override fun onDetachedFromWindow() {
        detached = true
        cancelStartFrame?.invoke()
        removeCallbacks(startDrawing)
        removeCallbacks(finishDrawing)
        removeCallbacks(fadeOverlay)
        removeCallbacks(removeOverlay)
        markAnimation?.cancel()
        markAnimation = null
        icon.animate().cancel()
        onRemoved()
        super.onDetachedFromWindow()
    }
}
