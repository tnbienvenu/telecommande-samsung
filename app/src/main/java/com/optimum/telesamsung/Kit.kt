package com.optimum.telesamsung

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Écran affiché dans la zone centrale de l'application. */
interface Screen {
    val view: View
    /** Appelé quand l'état d'une connexion ou d'un appareil change. */
    fun onState() {}
}

/** Fabrique de composants aux couleurs du système graphique. */
class Kit(private val ctx: Context, private val hapticOn: () -> Boolean) {

    fun dp(v: Int) = Ui.dp(ctx, v)

    fun button(
        label: String? = null,
        icon: Int = 0,
        shape: GlowButton.Shape = GlowButton.Shape.ROUND,
        vertical: Boolean = false,
        fill: Int? = null,
        glow: Boolean = false,
        textSp: Float = 13f,
        repeat: Boolean = false,
        fireOnUp: Boolean = false,
        reason: String? = null,
        desc: String? = null,
        tint: Int? = null,
        action: (() -> Unit)? = null
    ): GlowButton = GlowButton(ctx).also {
        it.shape = shape
        it.label = label
        it.iconRes = icon
        it.vertical = vertical
        it.fillColor = fill
        it.glow = glow
        it.textSp = textSp
        it.repeat = repeat
        it.fireOnUp = fireOnUp
        it.reason = reason
        it.iconTint = tint
        it.haptic = hapticOn
        it.onPress = action
        if (desc != null) it.contentDescription = desc
    }

    /** Ligne horizontale ; chaque élément reçoit un poids de largeur. */
    fun row(gapDp: Int = 6, vararg items: Pair<View, Float>): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val g = dp(gapDp) / 2
            items.forEach { (v, w) ->
                addView(v, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, w).apply {
                    setMargins(g, 0, g, 0)
                })
            }
        }

    fun text(
        value: String,
        sizeSp: Float = 14f,
        color: Int = Palette.text,
        bold: Boolean = false,
        gravity: Int = Gravity.START
    ): TextView = TextView(ctx).apply {
        text = value
        textSize = sizeSp
        setTextColor(color)
        this.gravity = gravity
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }

    fun section(title: String): TextView = text(title.uppercase(), 12f, Palette.text2, true).apply {
        letterSpacing = 0.08f
        setPadding(dp(4), dp(14), 0, dp(6))
    }

    fun card(): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = Ui.cardBackground(ctx)
        setPadding(dp(14), dp(12), dp(14), dp(14))
    }

    fun field(hint: String, value: String?, secret: Boolean = false, phone: Boolean = false): EditText =
        EditText(ctx).apply {
            this.hint = hint
            setHintTextColor(Palette.alpha(Palette.text2, 190))
            setTextColor(Palette.text)
            textSize = 15f
            setSingleLine()
            inputType = when {
                secret -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                phone -> InputType.TYPE_CLASS_PHONE
                else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            }
            background = Ui.fieldBackground(ctx)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setText(value.orEmpty())
        }

    fun scroll(child: View): ScrollView = ScrollView(ctx).apply {
        isFillViewport = true
        overScrollMode = View.OVER_SCROLL_NEVER
        isVerticalScrollBarEnabled = false
        addView(child, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun linearParams(h: Int = ViewGroup.LayoutParams.WRAP_CONTENT, top: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h).apply { topMargin = dp(top) }

    companion object {
        fun parseColor(hex: String) = Color.parseColor(hex)
    }
}
