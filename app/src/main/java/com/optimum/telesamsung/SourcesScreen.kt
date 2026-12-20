package com.optimum.telesamsung

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

class SourcesScreen(private val a: MainActivity) : Screen {

    private val kit = Kit(a) { a.hapticOn }
    private val root = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(Ui.dp(a, 6), Ui.dp(a, 2), Ui.dp(a, 6), Ui.dp(a, 12))
    }
    override val view: View = kit.scroll(root)

    private class Canon(val label: String, val icon: Int, val keys: List<String>, val exclude: List<String> = emptyList())

    private val canon = listOf(
        Canon("TV ARC / eARC", R.drawable.ic_tv, listOf("arc", "tv")),
        Canon("HDMI", R.drawable.ic_hdmi, listOf("hdmi"), listOf("arc")),
        Canon("Bluetooth", R.drawable.ic_bluetooth, listOf("bluetooth", "bt")),
        Canon("Wi-Fi", R.drawable.ic_wifi, listOf("wifi", "wi-fi", "network", "wlan")),
        Canon("Optique", R.drawable.ic_source, listOf("optical", "digital", "d.in", "toslink"))
    )

    init { onState() }

    private fun h(dpv: Int) = Ui.dp(a, dpv)

    override fun onState() {
        root.removeAllViews()

        root.addView(kit.section("Télévision"))
        val tv = kit.card()
        tv.addView(
            kit.row(
                8,
                kit.button("Source", R.drawable.ic_source, textSp = 13f, fireOnUp = true) { a.tvKey("KEY_SOURCE") } to 1f,
                kit.button("HDMI", R.drawable.ic_hdmi, textSp = 13f, fireOnUp = true) { a.tvKey("KEY_HDMI") } to 1f
            ),
            kit.linearParams(h(50))
        )
        tv.addView(
            kit.text(
                "La TV ne fournit pas la liste de ses entrées : « Source » ouvre le sélecteur sur l'écran, " +
                    "puis les flèches et OK de la télécommande choisissent l'entrée.",
                12f, Palette.text2
            ).apply { setPadding(0, h(8), 0, 0) }
        )
        root.addView(tv)

        root.addView(kit.section("Barre de son HW-Q850D"))
        val card = kit.card()
        val i = a.sbInfo
        val status = when (a.sbConn) {
            SbConn.CONNECTED -> "Connectée : sources lues sur la barre"
            SbConn.CHECKING -> "Vérification de la connexion…"
            SbConn.NOT_CONFIGURED -> "Non configurée : renseigne le jeton dans Paramètres"
            SbConn.TOKEN_ERROR -> "Jeton refusé ou expiré : génère-en un nouveau dans Paramètres"
            SbConn.ERROR -> "Barre injoignable : " + a.sbMessage
        }
        card.addView(kit.text(status, 12f, Palette.text2))

        val real = i?.inputs.orEmpty()
        val used = HashSet<String>()
        val items = ArrayList<GlowButton>()
        for (c in canon) {
            val match = real.firstOrNull { n ->
                c.keys.any { n.contains(it, ignoreCase = true) } && c.exclude.none { n.contains(it, ignoreCase = true) }
            }
            if (match != null) used.add(match)
            val btn = kit.button(c.label, c.icon, vertical = true, textSp = 11f, fireOnUp = true,
                reason = if (match == null) "Source non listée par la barre via SmartThings" else null) {
                if (match != null) a.stSetInput(match)
            }
            btn.selectedLook = match != null && match.equals(i?.input, ignoreCase = true)
            items.add(btn)
        }
        for (n in real) {
            if (n in used) continue
            val btn = kit.button(n, R.drawable.ic_source, vertical = true, textSp = 11f, fireOnUp = true) { a.stSetInput(n) }
            btn.selectedLook = n.equals(i?.input, ignoreCase = true)
            items.add(btn)
        }
        val perRow = 3
        items.chunked(perRow).forEach { chunk ->
            val pairs = chunk.map { it as View to 1f }.toMutableList()
            while (pairs.size < perRow) pairs.add(View(a) to 1f)
            card.addView(kit.row(8, *pairs.toTypedArray()), kit.linearParams(h(72), 8))
        }
        card.addView(
            kit.button("Actualiser", R.drawable.ic_search, textSp = 12f, fireOnUp = true) { a.refreshSoundbar() },
            kit.linearParams(h(44), 10)
        )
        if (i != null && i.input != null) {
            card.addView(kit.text("Source active : ${i.input}", 12f, Palette.text).apply { setPadding(0, h(8), 0, 0) })
        }
        root.addView(card)
    }
}
