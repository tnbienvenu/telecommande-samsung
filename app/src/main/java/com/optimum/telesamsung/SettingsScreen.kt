package com.optimum.telesamsung

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class SettingsScreen(private val a: MainActivity) : Screen {

    private val kit = Kit(a) { a.hapticOn }
    private val root = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(Ui.dp(a, 6), Ui.dp(a, 2), Ui.dp(a, 6), Ui.dp(a, 16))
    }
    override val view: View = kit.scroll(root)

    private lateinit var ipField: EditText
    private lateinit var tvStatus: TextView
    private lateinit var foundBox: LinearLayout
    private lateinit var tokenField: EditText
    private lateinit var deviceField: EditText
    private lateinit var sbResult: TextView
    private lateinit var tokenInfo: TextView
    private lateinit var orderBox: LinearLayout

    init { build() }

    private fun h(v: Int) = Ui.dp(a, v)

    private fun toggle(label: String, on: Boolean, change: (Boolean) -> Unit): View {
        var state = on
        val b = kit.button(
            if (state) "$label : activé" else "$label : désactivé",
            shape = GlowButton.Shape.PILL, textSp = 13f, fireOnUp = true
        )
        b.selectedLook = state
        b.onPress = {
            state = !state
            b.label = if (state) "$label : activé" else "$label : désactivé"
            b.selectedLook = state
            change(state)
        }
        return b
    }

    private fun build() {
        // ----- Apparence et comportement -----
        root.addView(kit.section("Apparence et comportement"))
        val look = kit.card()
        look.addView(
            kit.row(
                8,
                kit.button("Sombre", shape = GlowButton.Shape.PILL, fireOnUp = true) { a.setDarkMode(true) }
                    .also { it.selectedLook = Palette.dark } to 1f,
                kit.button("Clair", shape = GlowButton.Shape.PILL, fireOnUp = true) { a.setDarkMode(false) }
                    .also { it.selectedLook = !Palette.dark } to 1f
            ), kit.linearParams(h(46))
        )
        look.addView(
            toggle("Retour haptique", a.hapticOn) { a.prefs.edit().putBoolean("haptic", it).apply() },
            kit.linearParams(h(46), 8)
        )
        look.addView(
            toggle("Reconnexion automatique", a.autoReconnect) { a.prefs.edit().putBoolean("auto", it).apply() },
            kit.linearParams(h(46), 8)
        )
        root.addView(look)

        // ----- Télévision -----
        root.addView(kit.section("Télévision"))
        val tv = kit.card()
        ipField = kit.field("Adresse IP de la TV (ex. 192.168.1.109)", a.prefs.getString("ip", null), phone = true)
        tv.addView(ipField, kit.linearParams())
        tv.addView(
            kit.row(
                8,
                kit.button("Connecter", R.drawable.ic_wifi, fill = Palette.accent, fireOnUp = true) {
                    val ip = ipField.text.toString().trim()
                    if (ip.isEmpty()) Ui.toast(a, "Saisis l'adresse IP de la TV") else a.connectTv(ip)
                } to 1f,
                kit.button("Rechercher", R.drawable.ic_search, fireOnUp = true) { scanTv() } to 1f
            ), kit.linearParams(h(46), 8)
        )
        foundBox = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        tv.addView(foundBox, kit.linearParams())
        tvStatus = kit.text(a.tvMessage, 12f, Palette.text2).apply { setPadding(0, h(8), 0, 0) }
        tv.addView(tvStatus)
        tv.addView(
            kit.button("Oublier l'appairage de cette TV", textSp = 12f, fireOnUp = true) {
                val ip = ipField.text.toString().trim()
                if (ip.isNotEmpty()) {
                    a.secrets.remove("token_$ip")
                    Ui.toast(a, "Appairage oublié : la TV redemandera l'autorisation")
                }
            }, kit.linearParams(h(42), 8)
        )
        root.addView(tv)

        // ----- Barre de son -----
        root.addView(kit.section("Barre de son HW-Q850D (SmartThings)"))
        val sb = kit.card()
        val hasToken = a.secrets.get("st_token") != null
        tokenField = kit.field(
            if (hasToken) "Jeton enregistré (masqué) : saisis-en un nouveau pour le remplacer" else "Jeton d'accès SmartThings",
            null, secret = true
        )
        sb.addView(tokenField, kit.linearParams())
        tokenInfo = kit.text(tokenAgeText(), 12f, Palette.text2).apply { setPadding(0, h(6), 0, 0) }
        sb.addView(tokenInfo)
        val devId = a.secrets.get("st_device")
        deviceField = kit.field("Identifiant de la barre de son", devId?.let { mask(it) })
        sb.addView(deviceField, kit.linearParams(top = 8))
        sb.addView(
            kit.row(
                8,
                kit.button("Enregistrer", fill = Palette.accent, fireOnUp = true) { saveSb() } to 1f,
                kit.button("Trouver ma barre", R.drawable.ic_search, fireOnUp = true) { findSb() } to 1f
            ), kit.linearParams(h(46), 8)
        )
        sb.addView(
            kit.row(
                8,
                kit.button("Ouvrir la page des jetons", fireOnUp = true, textSp = 12f) { openTokenPage() } to 1f,
                kit.button("Coller et enregistrer", fill = Palette.accent, fireOnUp = true, textSp = 12f) { pasteToken() } to 1f
            ), kit.linearParams(h(44), 8)
        )
        sb.addView(
            kit.row(
                8,
                kit.button("Tester la connexion", fireOnUp = true, textSp = 12f) {
                    sbSay("Test en cours…")
                    a.refreshSoundbar { msg -> sbSay(msg) }
                } to 1f,
                kit.button("Diagnostic", fireOnUp = true, textSp = 12f) {
                    sbSay("Lecture des fonctions…")
                    a.diagnostic { msg -> sbSay(msg) }
                } to 1f
            ), kit.linearParams(h(44), 8)
        )
        sbResult = kit.text("", 12f, Palette.text).apply { setPadding(0, h(8), 0, 0); setTextIsSelectable(true) }
        sb.addView(sbResult)
        sb.addView(
            kit.text(
                "Jeton : account.smartthings.com/tokens (cases Appareils : lire et contrôler). " +
                    "Les jetons personnels expirent après 24 h.",
                11f, Palette.text2
            ).apply { setPadding(0, h(8), 0, 0) }
        )
        root.addView(sb)

        // ----- Disposition -----
        root.addView(kit.section("Disposition de la télécommande TV"))
        val lay = kit.card()
        orderBox = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        lay.addView(orderBox)
        lay.addView(
            kit.button("Rétablir l'ordre par défaut", textSp = 12f, fireOnUp = true) {
                a.prefs.edit().remove("order").remove("hidden").apply()
                renderOrder()
            }, kit.linearParams(h(42), 8)
        )
        root.addView(lay)
        renderOrder()

        // ----- Applications -----
        root.addView(kit.section("Applications favorites"))
        val apps = kit.card()
        apps.addView(
            kit.button("Gérer les applications favorites", R.drawable.ic_apps, fireOnUp = true) {
                TvScreen(a).showAppsDialog()
            }, kit.linearParams(h(46))
        )
        root.addView(apps)

        // ----- Sécurité -----
        root.addView(kit.section("Sécurité"))
        val sec = kit.card()
        sec.addView(
            kit.text(
                "Les jetons et identifiants sont chiffrés avec une clé de l'Android Keystore, masqués à l'écran, " +
                    "absents du code source et des journaux. Un jeton refusé ou expiré est signalé dans l'en-tête.",
                12f, Palette.text2
            )
        )
        root.addView(sec)
        root.addView(
            kit.text("Télécommande Samsung 2.0.0 · OPTIMUM ASSOCIÉS", 11f, Palette.text2, gravity = Gravity.CENTER)
                .apply { setPadding(0, h(14), 0, 0) }
        )
    }

    private fun mask(s: String): String = if (s.length <= 8) "••••" else s.take(4) + "••••" + s.takeLast(4)

    private fun tokenAgeText(): String {
        val t = a.secrets.savedAt("st_token")
        if (a.secrets.get("st_token") == null) return "Aucun jeton enregistré"
        if (t == 0L) return "Jeton enregistré (date inconnue)"
        val hours = (System.currentTimeMillis() - t) / 3_600_000L
        return if (hours >= 24) "Jeton enregistré il y a $hours h : probablement expiré"
        else "Jeton enregistré il y a $hours h (valable 24 h)"
    }

    private fun sbSay(t: String) = a.runOnUiThread { sbResult.text = t }

    private fun openTokenPage() {
        try {
            a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://account.smartthings.com/tokens")))
            sbSay("Crée un jeton (case Appareils), touche « Copier le jeton », reviens ici et touche « Coller et enregistrer ».")
        } catch (e: Exception) {
            sbSay("Impossible d'ouvrir le navigateur : va sur account.smartthings.com/tokens")
        }
    }

    /** Renouvellement en un geste : colle le jeton copié, l'enregistre et teste la barre. */
    private fun pasteToken() {
        val cm = a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(a)?.toString()?.trim().orEmpty()
        if (!Regex("^[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}$").matches(text)) {
            sbSay("Le presse-papiers ne contient pas de jeton SmartThings. Copie-le d'abord depuis la page des jetons.")
            return
        }
        if (!a.secrets.put("st_token", text)) {
            sbSay("Impossible de chiffrer le jeton sur cet appareil : jeton non enregistré")
            return
        }
        tokenField.setText("")
        tokenInfo.text = tokenAgeText()
        if (a.secrets.get("st_device") == null) {
            findSb()
            return
        }
        sbSay("Jeton collé et enregistré (chiffré). Test en cours…")
        a.refreshSoundbar { msg -> sbSay(msg) }
    }

    private fun saveSb() {
        val token = tokenField.text.toString().trim()
        if (token.isNotEmpty()) {
            if (!a.secrets.put("st_token", token)) {
                sbSay("Impossible de chiffrer le jeton sur cet appareil : jeton non enregistré")
                return
            }
            tokenField.setText("")
            tokenField.hint = "Jeton enregistré (masqué) : saisis-en un nouveau pour le remplacer"
        }
        val dev = deviceField.text.toString().trim()
        if (dev.isNotEmpty() && !dev.contains("••••")) a.secrets.put("st_device", dev)
        tokenInfo.text = tokenAgeText()
        sbSay("Enregistré (chiffré)")
        a.refreshSoundbar()
    }

    private fun findSb() {
        val typed = tokenField.text.toString().trim()
        if (typed.isNotEmpty()) saveSb()
        val token = a.secrets.get("st_token")
        if (token == null) {
            sbSay("Colle d'abord ton jeton SmartThings")
            return
        }
        sbSay("Recherche en cours…")
        a.smartThings.listDevices(token) { devices, error ->
            if (devices == null) {
                sbSay(error ?: "Erreur")
                return@listDevices
            }
            val match = devices.firstOrNull {
                it.name.contains("Q850", true) || it.name.contains("soundbar", true) || it.name.contains("HW-", true)
            }
            a.runOnUiThread {
                if (match != null) {
                    a.secrets.put("st_device", match.id)
                    deviceField.setText(mask(match.id))
                    sbResult.text = "Trouvée : ${match.name}"
                    a.refreshSoundbar()
                } else {
                    sbResult.text = "Aucune barre de son parmi ${devices.size} appareils : " +
                        devices.joinToString { it.name }
                }
            }
        }
    }

    private fun scanTv() {
        foundBox.removeAllViews()
        foundBox.addView(kit.text("Recherche sur le réseau local…", 12f, Palette.text2).apply {
            setPadding(0, h(8), 0, 0)
        })
        Thread {
            val found = NetworkScan.scan()
            a.runOnUiThread {
                foundBox.removeAllViews()
                if (found.isEmpty()) {
                    foundBox.addView(
                        kit.text("Aucune TV trouvée : vérifie qu'elle est allumée et sur le même Wi-Fi", 12f, Palette.text2)
                            .apply { setPadding(0, h(8), 0, 0) }
                    )
                } else {
                    found.forEach { ip ->
                        foundBox.addView(
                            kit.button("TV Samsung trouvée : $ip", R.drawable.ic_tv, shape = GlowButton.Shape.PILL,
                                textSp = 13f, fireOnUp = true) {
                                ipField.setText(ip)
                                a.connectTv(ip)
                            }, kit.linearParams(h(44), 6)
                        )
                    }
                }
            }
        }.start()
    }

    private fun renderOrder() {
        orderBox.removeAllViews()
        val order = a.loadTvOrder()
        val hidden = a.hiddenTvSections()
        order.forEachIndexed { idx, id ->
            val title = TvScreen.SECTION_TITLES[id] ?: id
            val up = kit.button(icon = R.drawable.ic_arrow_up, shape = GlowButton.Shape.CIRCLE, fireOnUp = true, desc = "Monter")
            up.reason = if (idx == 0) "Déjà en première position" else null
            up.onPress = { a.moveTvSection(id, -1); renderOrder() }
            val down = kit.button(icon = R.drawable.ic_arrow_down, shape = GlowButton.Shape.CIRCLE, fireOnUp = true, desc = "Descendre")
            down.reason = if (idx == order.size - 1) "Déjà en dernière position" else null
            down.onPress = { a.moveTvSection(id, 1); renderOrder() }
            val isHidden = id in hidden
            val eye = kit.button(if (isHidden) "Afficher" else "Masquer", textSp = 11f, fireOnUp = true)
            eye.reason = if (!isHidden && order.count { it !in hidden } <= 1) "Garde au moins un groupe affiché" else null
            eye.onPress = { a.setTvSectionHidden(id, !isHidden); renderOrder() }
            val label = kit.text(
                "${idx + 1}. $title" + if (isHidden) " (masqué)" else "", 12f,
                if (isHidden) Palette.text2 else Palette.text
            ).apply { gravity = Gravity.CENTER_VERTICAL }
            val line = LinearLayout(a).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(label, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
                addView(eye, LinearLayout.LayoutParams(h(70), h(38)).apply { rightMargin = h(6) })
                addView(up, LinearLayout.LayoutParams(h(44), h(44)))
                addView(down, LinearLayout.LayoutParams(h(44), h(44)))
            }
            orderBox.addView(line, kit.linearParams(h(50)))
        }
    }

    override fun onState() {
        tvStatus.text = a.tvMessage
        tokenInfo.text = tokenAgeText()
    }
}
