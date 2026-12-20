package com.optimum.telesamsung

import android.app.AlertDialog
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import org.json.JSONArray
import org.json.JSONObject

class AppItem(val name: String, val id: String, val key: String)

/** Applications favorites de la TV, mémorisées dans les préférences. */
object AppsStore {
    private val defaults = listOf(
        AppItem("Netflix", "11101200001", "netflix"),
        AppItem("Prime Video", "3201910019365", "prime"),
        AppItem("Disney+", "3201901017640", "disney"),
        AppItem("YouTube", "111299001912", "youtube")
    )

    fun load(prefs: android.content.SharedPreferences): MutableList<AppItem> {
        val raw = prefs.getString("apps", null) ?: return defaults.toMutableList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                AppItem(o.getString("n"), o.getString("id"), o.optString("k"))
            }.toMutableList()
        } catch (e: Exception) {
            defaults.toMutableList()
        }
    }

    fun save(prefs: android.content.SharedPreferences, list: List<AppItem>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("n", it.name).put("id", it.id).put("k", it.key)) }
        prefs.edit().putString("apps", arr.toString()).apply()
    }

    fun reset(prefs: android.content.SharedPreferences) = prefs.edit().remove("apps").apply()
}

class TvScreen(private val a: MainActivity) : Screen {

    private val kit = Kit(a) { a.hapticOn }
    override val view: View

    companion object {
        val SECTION_TITLES = linkedMapOf(
            "power" to "Alimentation et accès rapides",
            "nav" to "Volume, navigation et chaînes",
            "colors" to "Touches de couleur A B C D",
            "access" to "Image et accessibilité",
            "extra" to "Muet, liste des chaînes, HDMI",
            "media" to "Lecture",
            "apps" to "Applications favorites"
        )
    }

    init {
        view = kit.scroll(build())
    }

    private fun key(code: String): () -> Unit = { a.tvKey(code) }

    private fun build(): View {
        val col = FitColumn(a).apply {
            setPadding(Ui.dp(a, 4), Ui.dp(a, 2), Ui.dp(a, 4), Ui.dp(a, 6))
        }
        for (id in a.loadTvOrder()) {
            when (id) {
                "power" -> col.addRow(powerRow(), 52, 0.8f, 6)
                "nav" -> col.addRow(navBlock(), 196, 3.6f, 6)
                "colors" -> col.addRow(colorsRow(), 40, 0.55f, 6)
                "access" -> col.addRow(accessRow(), 44, 0.65f, 6)
                "extra" -> col.addRow(extraRow(), 40, 0.5f, 6)
                "media" -> col.addRow(mediaRow(), 56, 0.8f, 6)
                "apps" -> col.addRow(appsBlock(), 84, 1.0f, 6)
            }
        }
        return col
    }

    private fun powerRow(): View {
        val power = kit.button(
            icon = R.drawable.ic_power, shape = GlowButton.Shape.CIRCLE, fill = Palette.power,
            desc = "Marche / Arrêt", action = key("KEY_POWER")
        )
        return kit.row(
            6,
            power to 1f,
            kit.button("Accueil", R.drawable.ic_home, vertical = true, textSp = 11f, action = key("KEY_HOME")) to 1f,
            kit.button("Menu", R.drawable.ic_menu, vertical = true, textSp = 11f, action = key("KEY_MENU")) to 1f,
            kit.button("Guide", R.drawable.ic_guide, vertical = true, textSp = 11f, action = key("KEY_GUIDE")) to 1f,
            kit.button("Info", R.drawable.ic_info, vertical = true, textSp = 11f, action = key("KEY_INFO")) to 1f,
            kit.button("Smart Hub", R.drawable.ic_hub, vertical = true, textSp = 11f, action = key("KEY_HOME")) to 1f
        )
    }

    private fun navBlock(): View {
        val inner = FitColumn(a)

        val vol = RockerView(a).apply {
            label = "Vol"
            iconRes = R.drawable.ic_volume
            onPlus = key("KEY_VOLUP")
            onMinus = key("KEY_VOLDOWN")
            haptic = { a.hapticOn }
        }
        val ch = RockerView(a).apply {
            label = "CH"
            onPlus = key("KEY_CHUP")
            onMinus = key("KEY_CHDOWN")
            haptic = { a.hapticOn }
        }
        val pad = PadView(a).apply {
            setIcon(0, R.drawable.ic_arrow_up)
            setIcon(1, R.drawable.ic_arrow_right)
            setIcon(2, R.drawable.ic_arrow_down)
            setIcon(3, R.drawable.ic_arrow_left)
            centerText = "OK"
            actions[0] = key("KEY_UP")
            actions[1] = key("KEY_RIGHT")
            actions[2] = key("KEY_DOWN")
            actions[3] = key("KEY_LEFT")
            actions[4] = key("KEY_ENTER")
            haptic = { a.hapticOn }
        }
        inner.addRow(kit.row(2, vol to 1f, pad to 2.4f, ch to 1f), 150, 3f)

        val sub = kit.row(
            8,
            kit.button("Retour", R.drawable.ic_back, shape = GlowButton.Shape.PILL, textSp = 12f, action = key("KEY_RETURN")) to 1f,
            kit.button("Exit", R.drawable.ic_exit, shape = GlowButton.Shape.PILL, textSp = 12f, action = key("KEY_EXIT")) to 1f,
            kit.button("Source", R.drawable.ic_source, shape = GlowButton.Shape.PILL, textSp = 12f, action = key("KEY_SOURCE")) to 1f,
            kit.button("Outils", R.drawable.ic_tune, shape = GlowButton.Shape.PILL, textSp = 12f, action = key("KEY_TOOLS")) to 1f
        )
        inner.addRow(sub, 40, 0.4f, 6)
        return inner
    }

    private fun colorsRow(): View = kit.row(
        10,
        kit.button("A", fill = Palette.red, textSp = 20f, desc = "Touche A rouge", action = key("KEY_RED")) to 1f,
        kit.button("B", fill = Palette.green, textSp = 20f, desc = "Touche B verte", action = key("KEY_GREEN")) to 1f,
        kit.button("C", fill = Palette.yellow, textSp = 20f, desc = "Touche C jaune", action = key("KEY_YELLOW")) to 1f,
        kit.button("D", fill = Palette.blue, textSp = 20f, desc = "Touche D bleue", action = key("KEY_CYAN")) to 1f
    )

    private fun accessRow(): View = kit.row(
        8,
        kit.button("P.SIZE", R.drawable.ic_psize, textSp = 12f, action = key("KEY_PICTURE_SIZE")) to 1f,
        kit.button("Sous-titres", R.drawable.ic_cc, textSp = 12f, action = key("KEY_SUB_TITLE")) to 1.15f,
        kit.button("Audio-Desc.", R.drawable.ic_ad, textSp = 12f, action = key("KEY_AD")) to 1.15f
    )

    private fun extraRow(): View = kit.row(
        8,
        kit.button("Muet", R.drawable.ic_mute, shape = GlowButton.Shape.PILL, textSp = 12f, action = key("KEY_MUTE")) to 1f,
        kit.button("Liste", R.drawable.ic_list, shape = GlowButton.Shape.PILL, textSp = 12f, action = key("KEY_CH_LIST")) to 1f,
        kit.button("HDMI", R.drawable.ic_hdmi, shape = GlowButton.Shape.PILL, textSp = 12f, action = key("KEY_HDMI")) to 1f
    )

    private fun mediaRow(): View {
        val box = LinearLayout(a).apply {
            background = Ui.cardBackground(a, 22)
            setPadding(Ui.dp(a, 6), Ui.dp(a, 5), Ui.dp(a, 6), Ui.dp(a, 5))
        }
        val iconBtn = { icon: Int, desc: String, code: String, tint: Int? ->
            kit.button(icon = icon, shape = GlowButton.Shape.PILL, desc = desc, tint = tint, action = key(code))
        }
        val play = kit.button(
            icon = R.drawable.ic_play, shape = GlowButton.Shape.PILL, fill = Palette.accent, glow = true,
            desc = "Lecture", action = key("KEY_PLAY")
        )
        box.addView(
            kit.row(
                5,
                iconBtn(R.drawable.ic_rewind, "Retour rapide", "KEY_REWIND", null) to 1f,
                iconBtn(R.drawable.ic_rec, "Enregistrement", "KEY_REC", 0xFFFF4D5E.toInt()) to 1f,
                play to 1.3f,
                iconBtn(R.drawable.ic_pause, "Pause", "KEY_PAUSE", null) to 1f,
                iconBtn(R.drawable.ic_stop, "Arrêt", "KEY_STOP", null) to 1f,
                iconBtn(R.drawable.ic_ff, "Avance rapide", "KEY_FF", null) to 1f
            ),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        return box
    }

    private fun appsBlock(): View {
        val inner = FitColumn(a)
        val title = kit.text("Applications favorites", 13f, Palette.text, true).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(a, 6), 0, 0, 0)
        }
        inner.addRow(title, 22, 0f)
        val apps = AppsStore.load(a.prefs)
        val items = ArrayList<Pair<View, Float>>()
        apps.take(4).forEach { app -> items.add(appTile(app) to 1f) }
        items.add(
            kit.button("Canal+", R.drawable.ic_hdmi, vertical = true, textSp = 12f, desc = "HDMI 1 : décodeur Canal+", action = key("KEY_HDMI1")) to 1f
        )
        items.add(
            kit.button("Apps", R.drawable.ic_apps, vertical = true, textSp = 12f, desc = "Gérer les applications") {
                showAppsDialog()
            } to 1f
        )
        inner.addRow(kit.row(6, *items.toTypedArray()), 58, 1f, 2)
        return inner
    }

    // ---------- Logos : ressource logo_<clé> si présente, sinon logotype stylisé ----------
    private fun appTile(app: AppItem): GlowButton {
        val resId = a.resources.getIdentifier("logo_${app.key}", "drawable", a.packageName)
        val fill = when (app.key) {
            "prime" -> 0xFF0A4FBF.toInt()
            "disney" -> 0xFF0B1E5B.toInt()
            else -> null
        }
        val btn = kit.button(desc = app.name, fill = fill, glow = app.key == "prime") { a.launchApp(app.id) }
        btn.contentPainter = if (resId != 0) drawableLogo(resId) else wordmark(app)
        return btn
    }

    private fun drawableLogo(res: Int): (Canvas, RectF) -> Unit {
        val dr = a.getDrawable(res)
        return { c, r ->
            if (dr != null) {
                val pad = r.height() * 0.2f
                dr.setBounds((r.left + pad).toInt(), (r.top + pad).toInt(), (r.right - pad).toInt(), (r.bottom - pad).toInt())
                dr.draw(c)
            }
        }
    }

    private fun wordmark(app: AppItem): (Canvas, RectF) -> Unit {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val d = a.resources.displayMetrics.density
        fun fit(text: String, maxW: Float, startSp: Float) {
            tp.textSize = Ui.sp(a, startSp)
            while (tp.measureText(text) > maxW && tp.textSize > 8f * d) tp.textSize -= d
        }
        return when (app.key) {
            "netflix" -> { c, r ->
                tp.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                tp.color = 0xFFE50914.toInt()
                tp.letterSpacing = 0.02f
                fit("NETFLIX", r.width() - 14f * d, 20f)
                val fm = tp.fontMetrics
                c.drawText("NETFLIX", r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2f, tp)
            }
            "prime" -> { c, r ->
                tp.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                tp.color = 0xFFFFFFFF.toInt()
                tp.letterSpacing = 0f
                fit("video", r.width() - 18f * d, 17f)
                val fm = tp.fontMetrics
                val lh = fm.descent - fm.ascent
                val y0 = r.centerY() - lh * 0.55f
                c.drawText("prime", r.centerX(), y0 - fm.ascent - lh * 0.45f, tp)
                c.drawText("video", r.centerX(), y0 - fm.ascent + lh * 0.55f, tp)
                fill.style = Paint.Style.STROKE
                fill.strokeWidth = 2f * d
                fill.color = 0xFF00A8E1.toInt()
                fill.strokeCap = Paint.Cap.ROUND
                val sy = y0 + lh * 1.45f
                val path = Path().apply {
                    moveTo(r.centerX() - 16f * d, sy)
                    quadTo(r.centerX(), sy + 6f * d, r.centerX() + 16f * d, sy)
                }
                c.drawPath(path, fill)
            }
            "disney" -> { c, r ->
                tp.typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
                tp.color = 0xFFFFFFFF.toInt()
                tp.letterSpacing = 0f
                fit("Disney+", r.width() - 14f * d, 19f)
                val fm = tp.fontMetrics
                c.drawText("Disney+", r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2f, tp)
            }
            "youtube" -> { c, r ->
                val icon = RectF(r.left + 9f * d, r.centerY() - 8f * d, r.left + 9f * d + 22f * d, r.centerY() + 8f * d)
                fill.style = Paint.Style.FILL
                fill.color = 0xFFFF0000.toInt()
                c.drawRoundRect(icon, 5f * d, 5f * d, fill)
                fill.color = 0xFFFFFFFF.toInt()
                val tri = Path().apply {
                    moveTo(icon.centerX() - 3f * d, icon.centerY() - 4.5f * d)
                    lineTo(icon.centerX() + 5f * d, icon.centerY())
                    lineTo(icon.centerX() - 3f * d, icon.centerY() + 4.5f * d)
                    close()
                }
                c.drawPath(tri, fill)
                tp.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                tp.color = Palette.text
                tp.textAlign = Paint.Align.LEFT
                tp.letterSpacing = -0.03f
                fit("YouTube", r.right - icon.right - 12f * d, 14f)
                val fm = tp.fontMetrics
                c.drawText("YouTube", icon.right + 4f * d, r.centerY() - (fm.ascent + fm.descent) / 2f, tp)
                tp.textAlign = Paint.Align.CENTER
            }
            else -> { c, r ->
                tp.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                tp.color = Palette.text
                tp.letterSpacing = 0f
                fit(app.name, r.width() - 12f * d, 14f)
                val fm = tp.fontMetrics
                c.drawText(app.name, r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2f, tp)
            }
        }
    }

    // ---------- Gestion des applications favorites ----------
    fun showAppsDialog() {
        val apps = AppsStore.load(a.prefs)
        val box = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 8))
            setBackgroundColor(Palette.bg2)
        }
        val dialog = AlertDialog.Builder(a).setView(kit.scroll(box)).create()
        fun render() {
            box.removeAllViews()
            box.addView(kit.text("Applications favorites", 17f, Palette.text, true))
            box.addView(
                kit.text(
                    "Les 4 premières sont affichées sur la télécommande. Touche pour lancer sur la TV.",
                    12f, Palette.text2
                ).apply { setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 8)) }
            )
            apps.forEachIndexed { i, app ->
                val line = kit.row(
                    6,
                    kit.button(app.name, shape = GlowButton.Shape.PILL, textSp = 13f, fireOnUp = true) {
                        a.launchApp(app.id)
                    } to 3f,
                    kit.button(icon = R.drawable.ic_arrow_up, shape = GlowButton.Shape.CIRCLE, fireOnUp = true,
                        desc = "Monter").also { b ->
                        b.reason = if (i == 0) "Déjà en première position" else null
                        b.onPress = {
                            val x = apps.removeAt(i); apps.add(i - 1, x)
                            AppsStore.save(a.prefs, apps); render(); a.refreshScreen()
                        }
                    } to 1f,
                    kit.button(icon = R.drawable.ic_arrow_down, shape = GlowButton.Shape.CIRCLE, fireOnUp = true,
                        desc = "Descendre").also { b ->
                        b.reason = if (i == apps.size - 1) "Déjà en dernière position" else null
                        b.onPress = {
                            val x = apps.removeAt(i); apps.add(i + 1, x)
                            AppsStore.save(a.prefs, apps); render(); a.refreshScreen()
                        }
                    } to 1f,
                    kit.button(icon = R.drawable.ic_close, shape = GlowButton.Shape.CIRCLE, fireOnUp = true,
                        desc = "Supprimer") {
                        apps.removeAt(i); AppsStore.save(a.prefs, apps); render(); a.refreshScreen()
                    } to 1f
                )
                box.addView(line, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 46)).apply {
                    topMargin = Ui.dp(a, 4)
                })
            }
            box.addView(kit.section("Ajouter une application"))
            val name = kit.field("Nom (ex. Spotify)", null)
            val id = kit.field("Identifiant d'application de la TV", null, phone = false)
            box.addView(name, kit.linearParams())
            box.addView(id, kit.linearParams(top = 6))
            box.addView(
                kit.button("Ajouter", R.drawable.ic_plus, fill = Palette.accent, fireOnUp = true) {
                    val n = name.text.toString().trim()
                    val i = id.text.toString().trim()
                    if (n.isEmpty() || i.isEmpty()) {
                        Ui.toast(a, "Renseigne le nom et l'identifiant")
                    } else {
                        apps.add(AppItem(n, i, ""))
                        AppsStore.save(a.prefs, apps); render(); a.refreshScreen()
                    }
                },
                kit.linearParams(Ui.dp(a, 46), 8)
            )
            box.addView(
                kit.button("Rétablir la liste par défaut", fireOnUp = true, textSp = 12f) {
                    AppsStore.reset(a.prefs)
                    apps.clear(); apps.addAll(AppsStore.load(a.prefs)); render(); a.refreshScreen()
                },
                kit.linearParams(Ui.dp(a, 42), 6)
            )
            box.addView(
                kit.button("Fermer", fireOnUp = true) { dialog.dismiss() },
                kit.linearParams(Ui.dp(a, 44), 10)
            )
        }
        render()
        dialog.show()
    }
}
