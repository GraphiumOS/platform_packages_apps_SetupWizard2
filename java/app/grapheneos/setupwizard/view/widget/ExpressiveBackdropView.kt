package app.grapheneos.setupwizard.view.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import app.grapheneos.setupwizard.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Material 3 Expressive geometric backdrop inspired by Pixel Setup and GraphiumOS's
 * steel-blue default wallpaper palette. Renders a rotating scalloped ring, a sweeping
 * arc, and a subtle diagonal accent line.
 */
class ExpressiveBackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val primaryStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = resources.displayMetrics.density * 1.5f
        color = context.getColor(R.color.graphium_backdrop_stroke_primary)
    }

    private val secondaryStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = resources.displayMetrics.density * 1.2f
        color = context.getColor(R.color.graphium_backdrop_stroke_secondary)
    }

    private val softFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = context.getColor(R.color.graphium_backdrop_fill_soft)
    }

    private val scallopedPath = Path()
    private val arcRect = RectF()
    private var rotationDegrees = 0f
    private var animator: ValueAnimator? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startAnimationIfEnabled()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    private fun startAnimationIfEnabled() {
        if (!ValueAnimator.areAnimatorsEnabled()) return
        if (animator != null) return
        animator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 48_000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                rotationDegrees = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        buildScallopedPath(w.toFloat(), h.toFloat())
    }

    private fun buildScallopedPath(w: Float, h: Float) {
        scallopedPath.reset()
        if (w <= 0f || h <= 0f) return

        val baseRadius = w * 0.36f
        val amplitude = w * 0.022f
        val lobes = 14
        val steps = 220

        for (i in 0..steps) {
            val theta = (i.toDouble() / steps) * 2.0 * PI
            val r = baseRadius + amplitude * cos(lobes * theta)
            val x = (r * cos(theta)).toFloat()
            val y = (r * sin(theta)).toFloat()
            if (i == 0) scallopedPath.moveTo(x, y) else scallopedPath.lineTo(x, y)
        }
        scallopedPath.close()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Upper-right scalloped ring
        val cx = w * 0.62f
        val cy = h * 0.19f
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(rotationDegrees)
        canvas.drawPath(scallopedPath, softFillPaint)
        canvas.drawPath(scallopedPath, primaryStrokePaint)
        canvas.restore()

        // Sweeping mid-screen arc
        val arcRadius = w * 0.85f
        arcRect.set(
            w * 0.40f - arcRadius,
            h * 0.38f,
            w * 0.40f + arcRadius,
            h * 0.38f + arcRadius * 2f
        )
        canvas.drawArc(arcRect, 225f, 90f, false, secondaryStrokePaint)

        // Subtle diagonal accent line at bottom-left
        canvas.drawLine(0f, h * 0.84f, w * 0.34f, h, secondaryStrokePaint)
    }
}
