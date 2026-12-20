package com.optimum.telesamsung

import android.graphics.Color

/** Palette du système graphique : sombre par défaut, clair en option. */
object Palette {
    var dark = true

    val bg get() = if (dark) 0xFF080F19.toInt() else 0xFFEEF2F7.toInt()
    val bg2 get() = if (dark) 0xFF101C2B.toInt() else 0xFFFFFFFF.toInt()
    val key get() = if (dark) 0xFF1C2B3D.toInt() else 0xFFDCE4EE.toInt()
    val border get() = if (dark) 0xFF52677D.toInt() else 0xFF8FA1B5.toInt()
    val accent get() = if (dark) 0xFF008CFF.toInt() else 0xFF0072D6.toInt()
    val halo get() = if (dark) 0xFF00C8FF.toInt() else 0xFF00A8E0.toInt()
    val text get() = if (dark) 0xFFFFFFFF.toInt() else 0xFF0B1622.toInt()
    val text2 get() = if (dark) 0xFFA8B8CA.toInt() else 0xFF4A5B6E.toInt()
    val power get() = 0xFFD71932.toInt()
    val ok get() = if (dark) 0xFF50D866.toInt() else 0xFF1E9E3B.toInt()
    val warn get() = 0xFFFFB020.toInt()
    val error get() = 0xFFFF5A5F.toInt()

    val red = 0xFFD32F2F.toInt()
    val green = 0xFF2E9E4F.toInt()
    val yellow = 0xFFE5A800.toInt()
    val blue = 0xFF1976D2.toInt()

    fun lighten(c: Int, f: Float): Int = blend(c, Color.WHITE, f)
    fun darken(c: Int, f: Float): Int = blend(c, Color.BLACK, f)
    fun alpha(c: Int, a: Int): Int = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))

    private fun blend(a: Int, b: Int, f: Float): Int {
        val r = Color.red(a) + ((Color.red(b) - Color.red(a)) * f).toInt()
        val g = Color.green(a) + ((Color.green(b) - Color.green(a)) * f).toInt()
        val bl = Color.blue(a) + ((Color.blue(b) - Color.blue(a)) * f).toInt()
        return Color.rgb(r, g, bl)
    }
}
