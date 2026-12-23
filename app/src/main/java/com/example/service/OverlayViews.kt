package com.example.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.example.data.GestureRecorder
import com.example.model.SwipePath
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

object OverlayPalette {
    val panelBg = Color.parseColor("#E60B1224")
    val panelBorder = Color.parseColor("#553B82F6")
    val panelBorderActive = Color.parseColor("#CC00E5FF")
    val btnSurface = Color.parseColor("#26FFFFFF")
    val cyan = Color.parseColor("#00E5FF")
    val violet = Color.parseColor("#8B5CF6")
    val blue = Color.parseColor("#2563EB")
    val emerald = Color.parseColor("#10F5A0")
    val amber = Color.parseColor("#FFB020")
    val rose = Color.parseColor("#FF4D6D")
    val slate = Color.parseColor("#64748B")
    val white = Color.parseColor("#F8FAFC")
    val muted = Color.parseColor("#94A3B8")
    val darkInk = Color.parseColor("#05070E")
}

fun Float.dpToPx(context: Context): Int =
    (this * context.resources.displayMetrics.density).toInt()

fun makeRoundedDrawable(
    fillColor: Int,
    radiusPx: Float,
    strokeColor: Int = Color.TRANSPARENT,
    strokeWidthPx: Int = 0
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    cornerRadius = radiusPx
    setColor(fillColor)
    if (strokeWidthPx > 0) setStroke(strokeWidthPx, strokeColor)
}

fun makeGradientCircle(startColor: Int, endColor: Int): GradientDrawable = GradientDrawable(
    GradientDrawable.Orientation.TL_BR,
    intArrayOf(startColor, endColor)
).apply {
    shape = GradientDrawable.OVAL
}

enum class OverlayGlyph {
    PLAY, PAUSE, STOP, ADD, EYE, EYE_OFF, COLLAPSE, EXPAND, RECORD, CLOSE, DRAG, HOME
}

class OverlayIconView(
    context: Context,
    private var glyph: OverlayGlyph,
    private var tintColor: Int = OverlayPalette.white
) : View(context) {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val path = Path()

    fun setGlyph(newGlyph: OverlayGlyph, newTint: Int = tintColor) {
        glyph = newGlyph
        tintColor = newTint
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val s = minOf(w, h) * 0.44f
        val cx = w * 0.5f
        val cy = h * 0.5f
        strokePaint.color = tintColor
        strokePaint.strokeWidth = (s * 0.22f).coerceAtLeast(2.2f)
        fillPaint.color = tintColor
        path.reset()

        when (glyph) {
            OverlayGlyph.PLAY -> {
                path.moveTo(cx - s * 0.42f, cy - s * 0.62f)
                path.lineTo(cx + s * 0.64f, cy)
                path.lineTo(cx - s * 0.42f, cy + s * 0.62f)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            OverlayGlyph.PAUSE -> {
                val barW = s * 0.34f
                val barH = s * 1.15f
                val r = barW * 0.35f
                canvas.drawRoundRect(cx - s * 0.55f, cy - barH / 2, cx - s * 0.55f + barW, cy + barH / 2, r, r, fillPaint)
                canvas.drawRoundRect(cx + s * 0.55f - barW, cy - barH / 2, cx + s * 0.55f, cy + barH / 2, r, r, fillPaint)
            }
            OverlayGlyph.STOP -> {
                val half = s * 0.52f
                val r = s * 0.16f
                canvas.drawRoundRect(cx - half, cy - half, cx + half, cy + half, r, r, fillPaint)
            }
            OverlayGlyph.ADD -> {
                val arm = s * 0.62f
                canvas.drawLine(cx - arm, cy, cx + arm, cy, strokePaint)
                canvas.drawLine(cx, cy - arm, cx, cy + arm, strokePaint)
            }
            OverlayGlyph.EYE -> {
                val rx = s * 0.78f
                val ry = s * 0.46f
                path.moveTo(cx - rx, cy)
                path.quadTo(cx, cy - ry * 1.8f, cx + rx, cy)
                path.quadTo(cx, cy + ry * 1.8f, cx - rx, cy)
                canvas.drawPath(path, strokePaint)
                canvas.drawCircle(cx, cy, s * 0.22f, fillPaint)
            }
            OverlayGlyph.EYE_OFF -> {
                val rx = s * 0.76f
                val ry = s * 0.44f
                path.moveTo(cx - rx, cy)
                path.quadTo(cx, cy - ry * 1.7f, cx + rx, cy)
                path.quadTo(cx, cy + ry * 1.7f, cx - rx, cy)
                canvas.drawPath(path, strokePaint)
                canvas.drawLine(cx - s * 0.65f, cy - s * 0.65f, cx + s * 0.65f, cy + s * 0.65f, strokePaint)
            }
            OverlayGlyph.COLLAPSE -> {
                val d = s * 0.45f
                path.moveTo(cx - d, cy + d * 0.35f)
                path.lineTo(cx, cy - d * 0.55f)
                path.lineTo(cx + d, cy + d * 0.35f)
                canvas.drawPath(path, strokePaint)
            }
            OverlayGlyph.EXPAND -> {
                val d = s * 0.45f
                path.moveTo(cx - d, cy - d * 0.35f)
                path.lineTo(cx, cy + d * 0.55f)
                path.lineTo(cx + d, cy - d * 0.35f)
                canvas.drawPath(path, strokePaint)
            }
            OverlayGlyph.RECORD -> {
                canvas.drawCircle(cx, cy, s * 0.68f, strokePaint)
                canvas.drawCircle(cx, cy, s * 0.38f, fillPaint)
            }
            OverlayGlyph.CLOSE -> {
                val arm = s * 0.48f
                canvas.drawLine(cx - arm, cy - arm, cx + arm, cy + arm, strokePaint)
                canvas.drawLine(cx + arm, cy - arm, cx - arm, cy + arm, strokePaint)
            }
            OverlayGlyph.DRAG -> {
                val r = s * 0.14f
                val dx = s * 0.38f
                val dy = s * 0.32f
                for (ix in listOf(-1, 0, 1)) {
                    for (iy in listOf(-1, 1)) {
                        canvas.drawCircle(cx + ix * dx, cy + iy * dy * 0.65f, r, fillPaint)
                    }
                }
            }
            OverlayGlyph.HOME -> {
                val half = s * 0.55f
                path.moveTo(cx - half * 1.15f, cy - half * 0.05f)
                path.lineTo(cx, cy - half * 1.0f)
                path.lineTo(cx + half * 1.15f, cy - half * 0.05f)
                canvas.drawPath(path, strokePaint)
                canvas.drawRoundRect(
                    cx - half * 0.78f, cy - half * 0.1f,
                    cx + half * 0.78f, cy + half * 0.9f,
                    s * 0.1f, s * 0.1f, strokePaint
                )
            }
        }
    }
}

/**
 * Precision translucent crosshair target marker. Shows exact pixel under center dot
 * and pulses with an expanding neon ripple when automation fires at this marker.
 */
class TargetMarkerView(
    context: Context,
    var badgeText: String = "",
    var accentColor: Int = OverlayPalette.cyan,
    var secondaryColor: Int = OverlayPalette.violet
) : View(context) {

    var isTargetEnabled: Boolean = true
        set(value) {
            field = value
            invalidate()
        }

    var isLockedRunning: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private var pulseProgress: Float = 0f
    private var pulseAnimator: ValueAnimator? = null

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    fun triggerPulse() {
        pulseAnimator?.cancel()
        pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 280L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                pulseProgress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width * 0.5f
        val cy = height * 0.5f
        val density = resources.displayMetrics.density
        val baseRadius = minOf(width, height) * 0.34f
        val activeColor = when {
            !isTargetEnabled -> OverlayPalette.slate
            isLockedRunning -> OverlayPalette.emerald
            else -> accentColor
        }

        // Expanding ripple pulse
        if (pulseProgress in 0.01f..0.99f) {
            val alpha = ((1f - pulseProgress) * 200).toInt().coerceIn(0, 255)
            pulsePaint.color = Color.argb(alpha, Color.red(activeColor), Color.green(activeColor), Color.blue(activeColor))
            pulsePaint.strokeWidth = 2.5f * density * (1f - pulseProgress * 0.5f)
            canvas.drawCircle(cx, cy, baseRadius + pulseProgress * baseRadius * 0.48f, pulsePaint)
        }

        // Subtle outer glow halo
        fillPaint.color = Color.argb(if (isTargetEnabled) 44 else 22, Color.red(activeColor), Color.green(activeColor), Color.blue(activeColor))
        canvas.drawCircle(cx, cy, baseRadius + 4f * density, fillPaint)

        // Translucent dark inner disc so target stays legible on bright and dark apps
        fillPaint.color = Color.argb(if (isLockedRunning) 82 else 128, 7, 15, 28)
        canvas.drawCircle(cx, cy, baseRadius, fillPaint)

        // Gradient crisp ring
        ringPaint.strokeWidth = 2.6f * density
        ringPaint.shader = if (isTargetEnabled && !isLockedRunning) {
            LinearGradient(
                cx - baseRadius, cy - baseRadius,
                cx + baseRadius, cy + baseRadius,
                accentColor, secondaryColor, Shader.TileMode.CLAMP
            )
        } else {
            null
        }
        ringPaint.color = activeColor
        canvas.drawCircle(cx, cy, baseRadius, ringPaint)

        // Cardinal crosshair ticks
        tickPaint.color = activeColor
        tickPaint.strokeWidth = 1.8f * density
        val innerTick = baseRadius * 0.58f
        val outerTick = baseRadius * 0.96f
        canvas.drawLine(cx - outerTick, cy, cx - innerTick, cy, tickPaint)
        canvas.drawLine(cx + innerTick, cy, cx + outerTick, cy, tickPaint)
        canvas.drawLine(cx, cy - outerTick, cx, cy - innerTick, tickPaint)
        canvas.drawLine(cx, cy + innerTick, cx, cy + outerTick, tickPaint)

        // Center pinpoint dot
        fillPaint.color = if (isTargetEnabled) Color.WHITE else OverlayPalette.muted
        canvas.drawCircle(cx, cy, 2.8f * density, fillPaint)

        // Number / letter badge pill on top-right
        if (badgeText.isNotEmpty()) {
            val badgeR = 8.5f * density
            val bx = cx + baseRadius * 0.72f
            val by = cy - baseRadius * 0.72f
            fillPaint.color = activeColor
            canvas.drawCircle(bx, by, badgeR, fillPaint)
            textPaint.color = if (isTargetEnabled) OverlayPalette.darkInk else Color.WHITE
            textPaint.textSize = 10f * density
            val baseline = by - (textPaint.descent() + textPaint.ascent()) * 0.5f
            canvas.drawText(badgeText, bx, baseline, textPaint)
        }
    }
}

/**
 * Full-screen non-touchable canvas rendering directional swipe vector lines with arrowheads.
 */
class SwipeLinesOverlayView(context: Context) : View(context) {
    private var paths: List<SwipePath> = emptyList()
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arrowPath = Path()

    fun updatePaths(newPaths: List<SwipePath>) {
        paths = newPaths
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        paths.forEach { sp ->
            val alpha = if (sp.enabled) 230 else 80
            glowPaint.strokeWidth = 9f * density
            glowPaint.color = Color.argb(if (sp.enabled) 60 else 20, 0, 229, 255)
            canvas.drawLine(sp.startX, sp.startY, sp.endX, sp.endY, glowPaint)

            linePaint.strokeWidth = 3f * density
            linePaint.shader = if (sp.enabled) {
                LinearGradient(
                    sp.startX, sp.startY, sp.endX, sp.endY,
                    OverlayPalette.cyan, OverlayPalette.violet, Shader.TileMode.CLAMP
                )
            } else {
                null
            }
            linePaint.color = Color.argb(alpha, 100, 116, 139)
            canvas.drawLine(sp.startX, sp.startY, sp.endX, sp.endY, linePaint)

            // Arrowhead near end point
            val angle = atan2((sp.endY - sp.startY).toDouble(), (sp.endX - sp.startX).toDouble())
            val headLen = 13f * density
            val tipX = sp.endX - (cos(angle) * 18f * density).toFloat()
            val tipY = sp.endY - (sin(angle) * 18f * density).toFloat()
            arrowPath.reset()
            arrowPath.moveTo(
                tipX - (headLen * cos(angle - 0.5)).toFloat(),
                tipY - (headLen * sin(angle - 0.5)).toFloat()
            )
            arrowPath.lineTo(tipX, tipY)
            arrowPath.lineTo(
                tipX - (headLen * cos(angle + 0.5)).toFloat(),
                tipY - (headLen * sin(angle + 0.5)).toFloat()
            )
            linePaint.shader = null
            linePaint.color = if (sp.enabled) OverlayPalette.violet else Color.argb(alpha, 100, 116, 139)
            canvas.drawPath(arrowPath, linePaint)
        }
    }
}

/**
 * Full-screen translucent gesture capture surface. Records real raw screen-space pointer
 * paths so they replay at identical positions via AccessibilityService.dispatchGesture().
 */
@SuppressLint("ViewConstructor")
class GestureCaptureOverlayView(
    context: Context,
    private val captureSession: GestureRecorder.CaptureSession,
    private val onStrokeCountChanged: (Int) -> Unit
) : View(context) {

    private val bgPaint = Paint().apply {
        color = Color.parseColor("#54050A18")
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = OverlayPalette.rose
    }
    private val savedStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = OverlayPalette.violet
    }
    private val activeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = OverlayPalette.cyan
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = OverlayPalette.darkInk
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val path = Path()
    private val borderRect = RectF()
    private val locationOnScreen = IntArray(2)

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val t = SystemClock.uptimeMillis()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                captureSession.onDown(event.rawX, event.rawY, t)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                captureSession.onMove(event.rawX, event.rawY, t)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                captureSession.onUp(event.rawX, event.rawY, t)
                onStrokeCountChanged(captureSession.strokes.size)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        getLocationOnScreen(locationOnScreen)
        val ox = locationOnScreen[0].toFloat()
        val oy = locationOnScreen[1].toFloat()

        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        borderPaint.strokeWidth = 3f * density
        borderRect.set(1.5f * density, 1.5f * density, width - 1.5f * density, height - 1.5f * density)
        canvas.drawRect(borderRect, borderPaint)

        savedStrokePaint.strokeWidth = 4.5f * density
        captureSession.strokes.forEachIndexed { index, stroke ->
            val pts = stroke.points
            if (pts.isEmpty()) return@forEachIndexed
            if (stroke.isTap) {
                val p = pts.first()
                dotPaint.color = Color.argb(90, 139, 92, 246)
                canvas.drawCircle(p.x - ox, p.y - oy, 22f * density, dotPaint)
                dotPaint.color = OverlayPalette.violet
                canvas.drawCircle(p.x - ox, p.y - oy, 11f * density, dotPaint)
            } else {
                path.reset()
                path.moveTo(pts.first().x - ox, pts.first().y - oy)
                for (i in 1 until pts.size) {
                    path.lineTo(pts[i].x - ox, pts[i].y - oy)
                }
                canvas.drawPath(path, savedStrokePaint)
                dotPaint.color = OverlayPalette.violet
                canvas.drawCircle(pts.first().x - ox, pts.first().y - oy, 10f * density, dotPaint)
            }
            labelPaint.textSize = 10f * density
            val p0 = pts.first()
            val by = (p0.y - oy) - (labelPaint.descent() + labelPaint.ascent()) * 0.5f
            canvas.drawText("${index + 1}", p0.x - ox, by, labelPaint)
        }

        val active = captureSession.activePoints
        if (active.size >= 2) {
            activeStrokePaint.strokeWidth = 5f * density
            path.reset()
            path.moveTo(active.first().x - ox, active.first().y - oy)
            for (i in 1 until active.size) {
                path.lineTo(active[i].x - ox, active[i].y - oy)
            }
            canvas.drawPath(path, activeStrokePaint)
        } else if (active.size == 1) {
            dotPaint.color = OverlayPalette.cyan
            canvas.drawCircle(active.first().x - ox, active.first().y - oy, 14f * density, dotPaint)
        }
    }
}
