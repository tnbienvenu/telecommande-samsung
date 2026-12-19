package com.optimum.telesamsung

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var remote: SamsungRemote
    private lateinit var ipField: EditText
    private lateinit var statusText: TextView
    private val prefs by lazy { getSharedPreferences("tv", Context.MODE_PRIVATE) }

    private val bg = Color.parseColor("#101418")
    private val keyColor = Color.parseColor("#232A31")
    private val accent = Color.parseColor("#1E88E5")
    private val danger = Color.parseColor("#C62828")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        remote = SamsungRemote(
            onStatus = { status, message ->
                runOnUiThread {
                    statusText.text = message
                    statusText.setTextColor(
                        when (status) {
                            SamsungRemote.Status.CONNECTED -> Color.parseColor("#66BB6A")
                            SamsungRemote.Status.ERROR -> Color.parseColor("#EF5350")
                            else -> Color.parseColor("#B0BEC5")
                        }
                    )
                }
            },
            onToken = { prefs.edit().putString("token_" + currentIp(), it).apply() }
        )

        setContentView(buildUi())

        prefs.getString("ip", null)?.let {
            ipField.setText(it)
            remote.connect(it, prefs.getString("token_$it", null))
        }
    }

    override fun onDestroy() {
        remote.disconnect()
        super.onDestroy()
    }

    private fun currentIp() = ipField.text.toString().trim()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun connectNow() {
        val ip = currentIp()
        if (ip.isEmpty()) {
            statusText.text = "Saisis l'adresse IP de la TV"
            return
        }
        prefs.edit().putString("ip", ip).apply()
        remote.connect(ip, prefs.getString("token_$ip", null))
    }

    private fun key(code: String, v: View) {
        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (!remote.sendKey(code)) {
            statusText.text = "Non connecté : appuie sur Connecter"
            statusText.setTextColor(Color.parseColor("#EF5350"))
        }
    }

    private fun launch(appId: String, v: View) {
        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (!remote.launchApp(appId)) {
            statusText.text = "Non connecté : appuie sur Connecter"
            statusText.setTextColor(Color.parseColor("#EF5350"))
        }
    }

    private fun roundBg(color: Int, radius: Int = 16) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun keyButton(
        label: String,
        color: Int = keyColor,
        onClick: (View) -> Unit
    ) = Button(this).apply {
        text = label
        setTextColor(Color.WHITE)
        textSize = 15f
        isAllCaps = false
        background = roundBg(color)
        minHeight = 0
        minimumHeight = dp(56)
        setOnClickListener(onClick)
    }

    private fun grid(columns: Int, items: List<View>): GridLayout {
        val g = GridLayout(this).apply { columnCount = columns }
        items.forEach { v ->
            val lp = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f),
                GridLayout.spec(GridLayout.UNDEFINED, 1f)
            ).apply {
                width = 0
                height = ViewGroup.LayoutParams.WRAP_CONTENT
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            g.addView(v, lp)
        }
        return g
    }

    private fun space(): View = View(this)

    private fun title(text: String) = TextView(this).apply {
        this.text = text
        setTextColor(Color.parseColor("#90A4AE"))
        textSize = 12f
        setPadding(dp(4), dp(16), 0, dp(2))
    }

    private val smartThings = SmartThingsClient()
    private lateinit var stToken: EditText
    private lateinit var stDevice: EditText
    private lateinit var stStatus: TextView

    private fun field(hint: String, saved: String?, secret: Boolean) = EditText(this).apply {
        this.hint = hint
        setHintTextColor(Color.parseColor("#78909C"))
        setTextColor(Color.WHITE)
        setSingleLine()
        if (secret) {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        background = roundBg(keyColor, 12)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        setText(saved.orEmpty())
    }

    private fun stSay(text: String) = runOnUiThread { stStatus.text = text }

    private fun stSend(capability: String, command: String, args: List<Any> = emptyList()) {
        val token = stToken.text.toString().trim()
        val device = stDevice.text.toString().trim()
        if (token.isEmpty() || device.isEmpty()) {
            stSay("Renseigne le jeton et trouve ta barre de son")
            return
        }
        prefs.edit().putString("st_token", token).putString("st_device", device).apply()
        smartThings.command(token, device, capability, command, args) { stSay(it) }
    }

    private fun stCreds(): Pair<String, String>? {
        val token = stToken.text.toString().trim()
        val device = stDevice.text.toString().trim()
        if (token.isEmpty() || device.isEmpty()) {
            stSay("Renseigne le jeton et trouve ta barre de son")
            return null
        }
        return token to device
    }

    /** Passe à la source suivante, parmi celles que la barre déclare elle-même. */
    private fun stNextSource() {
        val (token, device) = stCreds() ?: return
        smartThings.status(token, device) { status, error ->
            if (status == null) {
                stSay(error ?: "Erreur")
                return@status
            }
            val src = status.optJSONObject("components")?.optJSONObject("main")
                ?.optJSONObject("mediaInputSource")
            val list = src?.optJSONObject("supportedInputSources")?.optJSONArray("value")
            if (list == null || list.length() == 0) {
                stSay("Cette barre n'expose pas la liste des sources (voir Diagnostic)")
                return@status
            }
            val sources = (0 until list.length()).map { list.getString(it) }
            val current = src?.optJSONObject("inputSource")?.optString("value")
            val next = sources[(sources.indexOf(current) + 1) % sources.size]
            stSay("Source : $next")
            smartThings.command(token, device, "mediaInputSource", "setInputSource", listOf(next)) {
                if (it != "OK") stSay(it)
            }
        }
    }

    /** Affiche les fonctions (capacités SmartThings) réellement exposées par la barre. */
    private fun stDiagnostic() {
        val (token, device) = stCreds() ?: return
        stSay("Lecture de l'état…")
        smartThings.status(token, device) { status, error ->
            if (status == null) {
                stSay(error ?: "Erreur")
                return@status
            }
            val main = status.optJSONObject("components")?.optJSONObject("main")
            val names = main?.keys()?.asSequence()?.toList()?.sorted().orEmpty()
            stSay("Fonctions exposées : " + names.joinToString(", "))
        }
    }

    private fun buildSoundbarPanel(): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(title("BARRE DE SON HW-Q850D (SmartThings)"))

        stToken = field("Jeton SmartThings", prefs.getString("st_token", null), true)
        stDevice = field("Identifiant de la barre de son", prefs.getString("st_device", null), false)
        stStatus = TextView(this).apply {
            setTextColor(Color.parseColor("#B0BEC5"))
            textSize = 13f
            setPadding(dp(4), dp(6), 0, dp(4))
        }
        val find = Button(this).apply {
            text = "Trouver ma barre de son"
            setTextColor(Color.WHITE)
            isAllCaps = false
            background = roundBg(accent, 12)
            setOnClickListener {
                val token = stToken.text.toString().trim()
                if (token.isEmpty()) {
                    stSay("Colle d'abord ton jeton SmartThings")
                    return@setOnClickListener
                }
                stSay("Recherche en cours…")
                smartThings.listDevices(token) { devices, error ->
                    if (devices == null) {
                        stSay(error ?: "Erreur")
                        return@listDevices
                    }
                    val match = devices.firstOrNull {
                        it.name.contains("Q850", true) || it.name.contains("soundbar", true) ||
                            it.name.contains("HW-", true)
                    }
                    runOnUiThread {
                        if (match != null) {
                            stDevice.setText(match.id)
                            prefs.edit().putString("st_token", token)
                                .putString("st_device", match.id).apply()
                            stStatus.text = "Trouvée : ${match.name}"
                        } else {
                            stStatus.text = "Aucune barre de son trouvée parmi ${devices.size} appareils : " +
                                devices.joinToString { it.name }
                        }
                    }
                }
            }
        }
        box.addView(stToken, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        box.addView(find, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
        box.addView(stDevice, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        box.addView(stStatus)

        // Disposition proche de la télécommande de la barre de son
        box.addView(
            grid(
                3, listOf(
                    keyButton("Allumer") { stSend("switch", "on") },
                    keyButton("Éteindre", danger) { stSend("switch", "off") },
                    keyButton("Source") { stNextSource() }
                )
            )
        )
        box.addView(
            grid(
                2, listOf(
                    keyButton("Lecture", accent) { stSend("mediaPlayback", "play") },
                    keyButton("Pause") { stSend("mediaPlayback", "pause") }
                )
            )
        )
        box.addView(
            grid(
                2, listOf(
                    keyButton("Muet") { stSend("audioMute", "mute") },
                    keyButton("Son") { stSend("audioMute", "unmute") },
                    keyButton("Vol +") { stSend("audioVolume", "volumeUp") },
                    keyButton("Vol −") { stSend("audioVolume", "volumeDown") }
                )
            )
        )
        box.addView(
            grid(1, listOf(keyButton("Diagnostic (fonctions disponibles)") { stDiagnostic() }))
        )
        return box
    }

    // ---- Groupes de boutons réorganisables (onglet TV) ----
    private class Group(val title: String, val content: () -> View)

    private val defaultOrder = listOf("power", "digits", "volume", "nav", "image", "media", "apps")
    private var editMode = false
    private lateinit var groupsBox: LinearLayout
    private lateinit var groups: Map<String, Group>

    private fun loadOrder(): MutableList<String> {
        val saved = prefs.getString("order", null)?.split(",")
            ?.filter { it in defaultOrder }?.distinct().orEmpty()
        return (saved + defaultOrder.filter { it !in saved }).toMutableList()
    }

    private fun move(id: String, delta: Int) {
        val order = loadOrder()
        val i = order.indexOf(id)
        val j = i + delta
        if (i < 0 || j < 0 || j >= order.size) return
        val other = order[j]
        order[j] = order[i]
        order[i] = other
        prefs.edit().putString("order", order.joinToString(",")).apply()
        renderGroups()
    }

    private fun smallButton(label: String, enabled: Boolean, onClick: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = roundBg(if (enabled) accent else keyColor, 10)
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.4f
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener { onClick() }
        }

    private fun renderGroups() {
        groupsBox.removeAllViews()
        val order = loadOrder()
        order.forEachIndexed { i, id ->
            val g = groups[id] ?: return@forEachIndexed
            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(
                    title(g.title),
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
                if (editMode) {
                    addView(
                        smallButton("Monter", i > 0) { move(id, -1) },
                        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36))
                            .apply { marginEnd = dp(6) }
                    )
                    addView(
                        smallButton("Descendre", i < order.size - 1) { move(id, 1) },
                        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36))
                    )
                }
            }
            groupsBox.addView(header)
            // En mode réorganisation, seuls les titres sont affichés pour déplacer plus facilement
            if (!editMode) groupsBox.addView(g.content())
        }
    }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(16), dp(20), dp(16), dp(24))
        }

        // Connexion
        ipField = EditText(this).apply {
            hint = "Adresse IP de la TV (ex. 192.168.1.20)"
            setHintTextColor(Color.parseColor("#78909C"))
            setTextColor(Color.WHITE)
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            setSingleLine()
            background = roundBg(keyColor, 12)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val connectBtn = Button(this).apply {
            text = "Connecter"
            setTextColor(Color.WHITE)
            isAllCaps = false
            background = roundBg(accent, 12)
            setPadding(dp(16), 0, dp(16), 0)
            setOnClickListener { connectNow() }
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(ipField, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(
                connectBtn,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)).apply {
                    marginStart = dp(8)
                }
            )
        }
        root.addView(row)

        statusText = TextView(this).apply {
            text = "Non connecté"
            setTextColor(Color.parseColor("#B0BEC5"))
            textSize = 13f
            setPadding(dp(4), dp(8), 0, dp(4))
        }
        root.addView(statusText)

        // Groupes de boutons, calqués sur la télécommande physique AA59-00581A
        groups = mapOf(
            "power" to Group("ALIMENTATION ET SOURCES") {
                grid(
                    3, listOf(
                        keyButton("Marche / Arrêt", danger) { key("KEY_POWER", it) },
                        keyButton("HDMI") { key("KEY_HDMI", it) },
                        keyButton("Source") { key("KEY_SOURCE", it) }
                    )
                )
            },
            "digits" to Group("CHIFFRES") {
                val digits = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9").map { d ->
                    keyButton(d) { key("KEY_$d", it) }
                } + listOf(
                    keyButton("TTX/MIX") { key("KEY_TTX_MIX", it) },
                    keyButton("0") { key("KEY_0", it) },
                    keyButton("PRE-CH") { key("KEY_PRECH", it) }
                )
                grid(3, digits)
            },
            "volume" to Group("VOLUME ET CHAÎNES") {
                grid(
                    3, listOf(
                        keyButton("Vol +") { key("KEY_VOLUP", it) },
                        keyButton("Muet") { key("KEY_MUTE", it) },
                        keyButton("Chaîne +") { key("KEY_CHUP", it) },
                        keyButton("Vol −") { key("KEY_VOLDOWN", it) },
                        keyButton("Liste") { key("KEY_CH_LIST", it) },
                        keyButton("Chaîne −") { key("KEY_CHDOWN", it) }
                    )
                )
            },
            "nav" to Group("MENUS ET NAVIGATION") {
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(
                        grid(
                            3, listOf(
                                keyButton("Menu") { key("KEY_MENU", it) },
                                keyButton("Smart Hub", accent) { key("KEY_HOME", it) },
                                keyButton("Guide") { key("KEY_GUIDE", it) },
                                keyButton("Tools") { key("KEY_TOOLS", it) },
                                keyButton("▲") { key("KEY_UP", it) },
                                keyButton("Info") { key("KEY_INFO", it) },
                                keyButton("◀") { key("KEY_LEFT", it) },
                                keyButton("OK", accent) { key("KEY_ENTER", it) },
                                keyButton("▶") { key("KEY_RIGHT", it) },
                                keyButton("Retour") { key("KEY_RETURN", it) },
                                keyButton("▼") { key("KEY_DOWN", it) },
                                keyButton("Exit") { key("KEY_EXIT", it) }
                            )
                        )
                    )
                    addView(
                        grid(
                            4, listOf(
                                keyButton("A", Color.parseColor("#D32F2F")) { key("KEY_RED", it) },
                                keyButton("B", Color.parseColor("#388E3C")) { key("KEY_GREEN", it) },
                                keyButton("C", Color.parseColor("#F9A825")) { key("KEY_YELLOW", it) },
                                keyButton("D", Color.parseColor("#1976D2")) { key("KEY_CYAN", it) }
                            )
                        )
                    )
                }
            },
            "image" to Group("IMAGE ET ACCESSIBILITÉ") {
                grid(
                    3, listOf(
                        keyButton("P.SIZE") { key("KEY_PICTURE_SIZE", it) },
                        keyButton("Sous-titres") { key("KEY_SUB_TITLE", it) },
                        keyButton("AD") { key("KEY_AD", it) }
                    )
                )
            },
            "media" to Group("LECTURE") {
                grid(
                    3, listOf(
                        keyButton("Retour rapide") { key("KEY_REWIND", it) },
                        keyButton("Pause") { key("KEY_PAUSE", it) },
                        keyButton("Avance rapide") { key("KEY_FF", it) },
                        keyButton("Enreg.") { key("KEY_REC", it) },
                        keyButton("Lecture") { key("KEY_PLAY", it) },
                        keyButton("Stop") { key("KEY_STOP", it) }
                    )
                )
            },
            "apps" to Group("APPLICATIONS") {
                grid(
                    2, listOf(
                        keyButton("YouTube") { launch("111299001912", it) },
                        keyButton("Netflix") { launch("11101200001", it) },
                        keyButton("Prime Video") { launch("3201910019365", it) },
                        keyButton("Disney+") { launch("3201901017640", it) }
                    )
                )
            }
        )

        // Barre d'outils de réorganisation
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(4), 0, 0)
        }
        groupsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun renderToolbar() {
            toolbar.removeAllViews()
            if (editMode) {
                toolbar.addView(
                    smallButton("Réinitialiser", true) {
                        prefs.edit().remove("order").apply()
                        renderGroups()
                    },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36))
                        .apply { marginEnd = dp(6) }
                )
            }
            toolbar.addView(
                smallButton(if (editMode) "Terminer" else "Réorganiser", true) {
                    editMode = !editMode
                    renderToolbar()
                    renderGroups()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36))
            )
        }
        renderToolbar()
        root.addView(toolbar)
        root.addView(groupsBox)
        renderGroups()

        // Deux télécommandes indépendantes : TV et barre de son
        val barPage = buildSoundbarPanel().apply {
            setPadding(dp(16), dp(8), dp(16), dp(24))
            visibility = View.GONE
        }

        val tabTv = Button(this)
        val tabBar = Button(this)
        fun select(tv: Boolean) {
            root.visibility = if (tv) View.VISIBLE else View.GONE
            barPage.visibility = if (tv) View.GONE else View.VISIBLE
            tabTv.background = roundBg(if (tv) accent else keyColor, 12)
            tabBar.background = roundBg(if (tv) keyColor else accent, 12)
            prefs.edit().putBoolean("tab_tv", tv).apply()
        }
        tabTv.apply {
            text = "TV Samsung"
            setTextColor(Color.WHITE)
            isAllCaps = false
            setOnClickListener { select(true) }
        }
        tabBar.apply {
            text = "Barre de son"
            setTextColor(Color.WHITE)
            isAllCaps = false
            setOnClickListener { select(false) }
        }
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), dp(12), dp(16), 0)
            addView(tabTv, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(4) })
            addView(tabBar, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginStart = dp(4) })
        }
        select(prefs.getBoolean("tab_tv", true))

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            addView(tabs)
            addView(root)
            addView(barPage)
        }

        return ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
            addView(outer)
        }
    }
}
