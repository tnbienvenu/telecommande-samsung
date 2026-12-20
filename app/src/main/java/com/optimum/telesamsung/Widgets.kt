package com.optimum.telesamsung

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.LinearGradient
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Utilitaires d'interface. */
object Ui {
    fun dp(ctx: Context, v: Float): Float = v * ctx.resources.displayMetrics.density
    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density + 0.5f).toInt()
    fun sp(ctx: Context, v: Float): Float = v * ctx.resources.displayMetrics.scaledDensity

    fun toast(ctx: Context, text: String) = Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()

    /** Halo lumineux : anneaux concentriques de plus en plus transparents. */
    fun drawHalo(c: Canvas, rect: RectF, radius: Float, color: Int, d: Float, strong: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val alphas = if (strong) intArrayOf(110, 70, 40, 18) else intArrayOf(70, 40, 20, 8)
        for (i in alphas.indices) {
            val grow = (i + 1) * 1.1f * d
            p.strokeWidth = 1.6f * d
            p.color = Palette.alpha(color, alphas[i])
            val r = RectF(rect.left - grow, rect.top - grow, rect.right + grow, rect.bottom + grow)
            c.drawRoundRect(r, radius + grow, radius + grow, p)
        }
    }

    fun cardBackground(ctx: Context, radiusDp: Int = 16): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Palette.lighten(Palette.bg2, 0.05f), Palette.bg2)
        ).apply {
            cornerRadius = dp(ctx, radiusDp.toFloat())
            setStroke(dp(ctx, 1), Palette.alpha(Palette.border, 130))
        }

    fun fieldBackground(ctx: Context): GradientDrawable = GradientDrawable().apply {
        setColor(Palette.key)
        cornerRadius = dp(ctx, 12f)
        setStroke(dp(ctx, 1), Palette.alpha(Palette.border, 160))
    }
}

/** Bouton bombé avec dégradé, bordure métallique, reflet, halo, effet de pression. */
open class GlowButton(ctx: Context) : View(ctx) {
    enum class Shape { ROUND, PILL, CIRCLE }

    var shape = Shape.ROUND
    var label: String? = null
        set(v) { field = v; contentDescription = v; invalidate() }
    var iconRes: Int = 0
        set(v) {
            field = v
            icon = if (v == 0) null else context.getDrawable(v)?.mutate()
            invalidate()
        }
    var iconTint: Int? = null
    var fillColor: Int? = null
    var glow = false
        set(v) { field = v; invalidate() }
    var selectedLook = false
        set(v) { field = v; invalidate() }
    var vertical = false
    var textSp = 13f
    var repeat = false
    var fireOnUp = false
    var haptic: () -> Boolean = { true }
    var contentPainter: ((Canvas, RectF) -> Unit)? = null
    var onPress: (() -> Unit)? = null

    /** Fonction indisponible : le bouton est grisé et explique pourquoi quand on l'appuie. */
    var reason: String? = null
        set(v) { field = v; refreshDim() }

    private var icon: Drawable? = null
    private var pressedLook = false
    private var cancelled = false
    private val rect = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.LEFT
    }
    private val repeater = object : Runnable {
        override fun run() {
            fire()
            postDelayed(this, 130)
        }
    }

    init { isClickable = true }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        refreshDim()
    }

    private fun refreshDim() {
        alpha = if (!isEnabled || reason != null) 0.42f else 1f
    }

    private fun fire() {
        val r = reason
        if (r != null) {
            Ui.toast(context, r)
            return
        }
        if (haptic()) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        onPress?.invoke()
    }

    private fun press(on: Boolean) {
        pressedLook = on
        animate().scaleX(if (on) 0.94f else 1f).scaleY(if (on) 0.94f else 1f)
            .setDuration(if (on) 70 else 130).start()
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelled = false
                press(true)
                if (!fireOnUp) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    fire()
                    if (repeat && reason == null) postDelayed(repeater, 420)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (fireOnUp && (e.x < 0 || e.y < 0 || e.x > width || e.y > height)) {
                    cancelled = true
                    press(false)
                }
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(repeater)
                val wasPressed = pressedLook
                press(false)
                if (fireOnUp && wasPressed && !cancelled) fire()
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(repeater)
                cancelled = true
                press(false)
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDetachedFromWindow() {
        removeCallbacks(repeater)
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val pad = if (glow || selectedLook) 5f * d else 1.5f * d
        rect.set(pad, pad, w - pad, h - pad)
        val radius = when (shape) {
            Shape.CIRCLE -> min(rect.width(), rect.height()) / 2f
            Shape.PILL -> rect.height() / 2f
            Shape.ROUND -> 12f * d
        }
        if (shape == Shape.CIRCLE) {
            val s = min(rect.width(), rect.height())
            val cx = rect.centerX()
            val cy = rect.centerY()
            rect.set(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2)
        }
        val base = when {
            selectedLook -> Palette.accent
            else -> fillColor ?: Palette.key
        }
        if (glow || selectedLook) Ui.drawHalo(c, rect, radius, Palette.halo, d, selectedLook)

        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            0f, rect.top, 0f, rect.bottom,
            Palette.lighten(base, if (Palette.dark) 0.14f else 0.35f),
            Palette.darken(base, if (Palette.dark) 0.22f else 0.08f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(rect, radius, radius, paint)
        paint.shader = null

        // Reflet métallique sur le haut
        c.save()
        c.clipRect(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.45f)
        paint.color = Palette.alpha(0xFFFFFFFF.toInt(), if (Palette.dark) 26 else 60)
        c.drawRoundRect(rect, radius, radius, paint)
        c.restore()

        // Bordure fine
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f * d
        paint.color = if (glow || selectedLook) Palette.alpha(Palette.halo, 220)
        else Palette.alpha(Palette.border, 200)
        c.drawRoundRect(rect, radius, radius, paint)

        if (pressedLook) {
            paint.style = Paint.Style.FILL
            paint.color = Palette.alpha(Palette.halo, 85)
            c.drawRoundRect(rect, radius, radius, paint)
        }

        val painter = contentPainter
        if (painter != null) {
            painter(c, rect)
            return
        }
        drawContent(c, rect, d)
    }

    private fun drawContent(c: Canvas, r: RectF, d: Float) {
        val ic = icon
        val txt = label
        val fg = iconTint ?: if (selectedLook) 0xFFFFFFFF.toInt() else Palette.text
        ic?.setTint(fg)
        textPaint.color = fg
        textPaint.textSize = Ui.sp(context, textSp)
        val availW = r.width() - 10f * d
        if (txt != null) {
            while (textPaint.measureText(txt) > availW && textPaint.textSize > Ui.sp(context, 9f)) {
                textPaint.textSize -= 1f * d
            }
        }
        val fm = textPaint.fontMetrics
        val textH = fm.descent - fm.ascent
        if (ic != null && txt != null && vertical) {
            val isz = min(r.height() * 0.42f, 26f * d).toInt()
            val gap = 2f * d
            val total = isz + gap + textH
            val top = r.centerY() - total / 2f
            val cx = r.centerX().toInt()
            ic.setBounds(cx - isz / 2, top.toInt(), cx + isz / 2, top.toInt() + isz)
            ic.draw(c)
            val tw = textPaint.measureText(txt)
            c.drawText(txt, r.centerX() - tw / 2f, top + isz + gap - fm.ascent, textPaint)
        } else if (ic != null && txt != null) {
            val isz = (20f * d).toInt()
            val gap = 6f * d
            val tw = textPaint.measureText(txt)
            val total = isz + gap + tw
            val left = r.centerX() - total / 2f
            val cy = r.centerY().toInt()
            ic.setBounds(left.toInt(), cy - isz / 2, left.toInt() + isz, cy + isz / 2)
            ic.draw(c)
            c.drawText(txt, left + isz + gap, r.centerY() - (fm.ascent + fm.descent) / 2f, textPaint)
        } else if (ic != null) {
            val isz = (min(r.width(), r.height()) * 0.5f).toInt()
            val cx = r.centerX().toInt()
            val cy = r.centerY().toInt()
            ic.setBounds(cx - isz / 2, cy - isz / 2, cx + isz / 2, cy + isz / 2)
            ic.draw(c)
        } else if (txt != null) {
            val tw = textPaint.measureText(txt)
            c.drawText(txt, r.centerX() - tw / 2f, r.centerY() - (fm.ascent + fm.descent) / 2f, textPaint)
        }
    }
}

/** Pavé circulaire à cinq zones (haut, droite, bas, gauche, centre), pour la TV et la lecture audio. */
class PadView(ctx: Context) : View(ctx) {
    val icons = IntArray(5)
    val actions = arrayOfNulls<() -> Unit>(5)
    val reasons = arrayOfNulls<String>(5)
    var centerText: String? = null
    var repeatArrows = true
    var haptic: () -> Boolean = { true }

    private val drawables = arrayOfNulls<Drawable>(5)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val oval = RectF()
    private var zone = -1
    private var cx = 0f
    private var cy = 0f
    private var radius = 0f
    private val repeater = object : Runnable {
        override fun run() {
            fire(zone)
            postDelayed(this, 130)
        }
    }

    init { isClickable = true }

    fun setIcon(zone: Int, res: Int) {
        icons[zone] = res
        drawables[zone] = if (res == 0) null else context.getDrawable(res)?.mutate()
        invalidate()
    }

    private fun zoneAt(x: Float, y: Float): Int {
        val dx = x - cx
        val dy = y - cy
        val r = hypot(dx, dy)
        if (r > radius * 1.04f) return -1
        if (r <= radius * 0.40f) return 4
        return if (abs(dx) > abs(dy)) (if (dx > 0) 1 else 3) else (if (dy > 0) 2 else 0)
    }

    private fun fire(z: Int) {
        if (z < 0) return
        val reason = reasons[z]
        if (reason != null) {
            Ui.toast(context, reason)
            return
        }
        if (haptic()) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        actions[z]?.invoke()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                zone = zoneAt(e.x, e.y)
                if (zone < 0) return false
                parent?.requestDisallowInterceptTouchEvent(true)
                invalidate()
                fire(zone)
                if (repeatArrows && zone != 4 && reasons[zone] == null) postDelayed(repeater, 420)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(repeater)
                zone = -1
                invalidate()
                if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDetachedFromWindow() {
        removeCallbacks(repeater)
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        cx = width / 2f
        cy = height / 2f
        radius = min(width, height) / 2f - 5f * d
        oval.set(cx - radius, cy - radius, cx + radius, cy + radius)

        // Corps du pavé
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx, cy - radius * 0.35f, radius * 1.3f,
            Palette.lighten(Palette.key, if (Palette.dark) 0.16f else 0.4f),
            Palette.darken(Palette.key, if (Palette.dark) 0.45f else 0.08f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, radius, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.2f * d
        paint.color = Palette.alpha(Palette.border, 220)
        c.drawCircle(cx, cy, radius, paint)

        // Séparations diagonales
        paint.strokeWidth = 1f * d
        paint.color = Palette.alpha(Palette.border, 110)
        val k = 0.7071f
        for (sx in intArrayOf(-1, 1)) {
            for (sy in intArrayOf(-1, 1)) {
                c.drawLine(
                    cx + sx * radius * 0.40f * k, cy + sy * radius * 0.40f * k,
                    cx + sx * radius * k, cy + sy * radius * k, paint
                )
            }
        }

        // Zone pressée
        if (zone in 0..3) {
            val start = when (zone) { 1 -> -45f; 2 -> 45f; 3 -> 135f; else -> 225f }
            paint.style = Paint.Style.FILL
            paint.color = Palette.alpha(Palette.halo, 80)
            c.drawArc(oval, start, 90f, true, paint)
        }

        // Icônes des quatre directions
        val dist = radius * 0.70f
        val isz = (radius * 0.26f).toInt()
        val pos = arrayOf(
            floatArrayOf(cx, cy - dist), floatArrayOf(cx + dist, cy),
            floatArrayOf(cx, cy + dist), floatArrayOf(cx - dist, cy)
        )
        for (i in 0..3) {
            val dr = drawables[i] ?: continue
            dr.setTint(Palette.text)
            dr.alpha = if (reasons[i] != null) 90 else 255
            val x = pos[i][0].toInt()
            val y = pos[i][1].toInt()
            dr.setBounds(x - isz / 2, y - isz / 2, x + isz / 2, y + isz / 2)
            dr.draw(c)
        }

        // Bouton central avec halo
        val cr = radius * 0.40f
        val cRect = RectF(cx - cr, cy - cr, cx + cr, cy + cr)
        Ui.drawHalo(c, cRect, cr, Palette.halo, d, true)
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx, cy - cr * 0.4f, cr * 1.4f,
            Palette.lighten(Palette.key, if (Palette.dark) 0.1f else 0.3f),
            Palette.darken(Palette.key, if (Palette.dark) 0.55f else 0.1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, cr, paint)
        paint.shader = null
        if (zone == 4) {
            paint.color = Palette.alpha(Palette.halo, 90)
            c.drawCircle(cx, cy, cr, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f * d
        paint.color = Palette.halo
        c.drawCircle(cx, cy, cr, paint)

        val ct = centerText
        if (ct != null) {
            textPaint.color = Palette.text
            textPaint.textSize = cr * 0.9f
            val fm = textPaint.fontMetrics
            c.drawText(ct, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint)
        } else {
            val dr = drawables[4]
            if (dr != null) {
                val s = (cr * 1.0f).toInt()
                dr.setTint(Palette.text)
                dr.alpha = if (reasons[4] != null) 90 else 255
                dr.setBounds((cx - s / 2).toInt(), (cy - s / 2).toInt(), (cx + s / 2).toInt(), (cy + s / 2).toInt())
                dr.draw(c)
            }
        }
    }
}

/** Commande verticale en pilule : + en haut, − en bas, libellé et icône au centre. */
class RockerView(ctx: Context) : View(ctx) {
    var label: String = ""
    var iconRes: Int = 0
        set(v) { field = v; icon = if (v == 0) null else context.getDrawable(v)?.mutate(); invalidate() }
    var onPlus: (() -> Unit)? = null
    var onMinus: (() -> Unit)? = null
    var repeat = true
    var haptic: () -> Boolean = { true }
    var reason: String? = null
        set(v) { field = v; alpha = if (v != null) 0.42f else 1f }

    private var icon: Drawable? = null
    private var zone = -1 // 0 = plus, 1 = moins
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()
    private val repeater = object : Runnable {
        override fun run() {
            fire(zone)
            postDelayed(this, 130)
        }
    }

    init { isClickable = true }

    private fun fire(z: Int) {
        val r = reason
        if (r != null) {
            Ui.toast(context, r)
            return
        }
        if (haptic()) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (z == 0) onPlus?.invoke() else if (z == 1) onMinus?.invoke()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                zone = if (e.y < height / 2f) 0 else 1
                parent?.requestDisallowInterceptTouchEvent(true)
                invalidate()
                fire(zone)
                if (repeat && reason == null) postDelayed(repeater, 420)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(repeater)
                zone = -1
                invalidate()
                if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDetachedFromWindow() {
        removeCallbacks(repeater)
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val pad = 5f * d
        rect.set(pad, pad, width - pad, height - pad)
        val radius = rect.width() / 2f
        Ui.drawHalo(c, rect, radius, Palette.halo, d, false)

        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            rect.left, 0f, rect.right, 0f,
            Palette.lighten(Palette.key, if (Palette.dark) 0.12f else 0.3f),
            Palette.darken(Palette.key, if (Palette.dark) 0.3f else 0.08f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(rect, radius, radius, paint)
        paint.shader = null

        if (zone >= 0) {
            c.save()
            val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
            c.clipPath(clip)
            paint.color = Palette.alpha(Palette.halo, 90)
            if (zone == 0) c.drawRect(rect.left, rect.top, rect.right, rect.centerY(), paint)
            else c.drawRect(rect.left, rect.centerY(), rect.right, rect.bottom, paint)
            c.restore()
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.6f * d
        paint.color = Palette.alpha(Palette.halo, 230)
        c.drawRoundRect(rect, radius, radius, paint)

        // Signes + et −
        paint.strokeWidth = 3.2f * d
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = Palette.text
        val half = rect.width() * 0.17f
        val cx = rect.centerX()
        val yPlus = rect.top + rect.height() * 0.17f
        val yMinus = rect.bottom - rect.height() * 0.17f
        c.drawLine(cx - half, yPlus, cx + half, yPlus, paint)
        c.drawLine(cx, yPlus - half, cx, yPlus + half, paint)
        c.drawLine(cx - half, yMinus, cx + half, yMinus, paint)
        paint.strokeCap = Paint.Cap.BUTT

        // Icône et libellé au centre
        val ic = icon
        textPaint.color = Palette.text
        textPaint.textSize = Ui.sp(context, 13f)
        val fm = textPaint.fontMetrics
        val isz = (rect.width() * 0.38f).toInt()
        val th = fm.descent - fm.ascent
        val total = (if (ic != null) isz + 3f * d else 0f) + th
        val top = rect.centerY() - total / 2f
        var y = top
        if (ic != null) {
            ic.setTint(Palette.text)
            ic.setBounds((cx - isz / 2).toInt(), y.toInt(), (cx + isz / 2).toInt(), y.toInt() + isz)
            ic.draw(c)
            y += isz + 3f * d
        }
        c.drawText(label, cx, y - fm.ascent, textPaint)
    }
}

/** Pastille d'état avec point de couleur ; sert aussi de sélecteur d'appareil. */
class StatusChip(ctx: Context) : View(ctx) {
    var text: String = ""
        set(v) { field = v; invalidate() }
    var dotColor: Int = 0xFF8A99AA.toInt()
        set(v) { field = v; invalidate() }
    var active = false
        set(v) { field = v; invalidate() }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val rect = RectF()

    init { isClickable = true }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val pad = 3f * d
        rect.set(pad, pad, width - pad, height - pad)
        val r = rect.height() / 2f
        if (active) Ui.drawHalo(c, rect, r, Palette.halo, d, false)
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            0f, rect.top, 0f, rect.bottom,
            Palette.lighten(Palette.bg2, 0.06f), Palette.darken(Palette.bg2, 0.1f), Shader.TileMode.CLAMP
        )
        c.drawRoundRect(rect, r, r, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.2f * d
        paint.color = if (active) Palette.halo else Palette.alpha(Palette.border, 200)
        c.drawRoundRect(rect, r, r, paint)

        val dot = 4.5f * d
        val dx = rect.left + 12f * d + dot
        paint.style = Paint.Style.FILL
        paint.color = dotColor
        c.drawCircle(dx, rect.centerY(), dot, paint)

        textPaint.color = Palette.text
        textPaint.textSize = Ui.sp(context, 11.5f)
        val avail = rect.right - (dx + dot + 8f * d) - 10f * d
        val shown = TextUtils.ellipsize(text, textPaint, max(avail, 1f), TextUtils.TruncateAt.END).toString()
        val fm = textPaint.fontMetrics
        c.drawText(shown, dx + dot + 8f * d, rect.centerY() - (fm.ascent + fm.descent) / 2f, textPaint)
    }
}

/**
 * Colonne qui répartit la hauteur disponible entre ses lignes selon leur poids,
 * sans jamais passer sous leur hauteur minimale (sinon l'écran défile).
 */
class FitColumn(ctx: Context) : ViewGroup(ctx) {
    class LP(width: Int, var minH: Int, var weight: Float) : ViewGroup.MarginLayoutParams(width, minH) {
        var assigned = 0
    }

    override fun checkLayoutParams(p: ViewGroup.LayoutParams?): Boolean = p is LP
    override fun generateDefaultLayoutParams(): ViewGroup.LayoutParams = LP(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
    override fun generateLayoutParams(attrs: AttributeSet?): ViewGroup.LayoutParams = LP(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
    override fun generateLayoutParams(p: ViewGroup.LayoutParams?): ViewGroup.LayoutParams = LP(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)

    fun addRow(v: View, minDp: Int, weight: Float, topMarginDp: Int = 0) {
        val lp = LP(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(context, minDp), weight)
        lp.topMargin = Ui.dp(context, topMarginDp)
        addView(v, lp)
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val wSize = MeasureSpec.getSize(wSpec)
        val hMode = MeasureSpec.getMode(hSpec)
        val hSize = MeasureSpec.getSize(hSpec)
        var sumMin = 0
        var sumW = 0f
        for (i in 0 until childCount) {
            val ch = getChildAt(i)
            if (ch.visibility == GONE) continue
            val lp = ch.layoutParams as LP
            sumMin += lp.minH + lp.topMargin + lp.bottomMargin
            sumW += lp.weight
        }
        val padV = paddingTop + paddingBottom
        val avail = if (hMode == MeasureSpec.UNSPECIFIED) sumMin else max(hSize - padV, sumMin)
        val extra = avail - sumMin
        for (i in 0 until childCount) {
            val ch = getChildAt(i)
            if (ch.visibility == GONE) continue
            val lp = ch.layoutParams as LP
            lp.assigned = lp.minH + if (sumW > 0f) (extra * lp.weight / sumW).toInt() else 0
            val cw = wSize - paddingLeft - paddingRight - lp.leftMargin - lp.rightMargin
            ch.measure(
                MeasureSpec.makeMeasureSpec(max(cw, 0), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(lp.assigned, MeasureSpec.EXACTLY)
            )
        }
        setMeasuredDimension(wSize, avail + padV)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        var y = paddingTop
        for (i in 0 until childCount) {
            val ch = getChildAt(i)
            if (ch.visibility == GONE) continue
            val lp = ch.layoutParams as LP
            y += lp.topMargin
            val x = paddingLeft + lp.leftMargin
            ch.layout(x, y, x + ch.measuredWidth, y + lp.assigned)
            y += lp.assigned + lp.bottomMargin
        }
    }
}
