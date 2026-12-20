package com.optimum.telesamsung

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    lateinit var prefs: SharedPreferences
    lateinit var secrets: SecureStore
    val smartThings = SmartThingsClient()
    private lateinit var remote: SamsungRemote
    private val main = Handler(Looper.getMainLooper())

    // État de la TV
    private var tvIp: String = ""
    private var tvStatus = SamsungRemote.Status.DISCONNECTED
    var tvMessage: String = "Non connecté"
        private set

    // État de la barre de son
    var sbConn = SbConn.NOT_CONFIGURED
        private set
    var sbMessage = ""
        private set
    var sbInfo: SoundbarInfo? = null
        private set

    private var tab = 0
    private var screen: Screen? = null

    private lateinit var root: LinearLayout
    private lateinit var content: FrameLayout
    private lateinit var subtitle: TextView
    private lateinit var chipTv: StatusChip
    private lateinit var chipSb: StatusChip
    private val navButtons = ArrayList<GlowButton>()

    val hapticOn: Boolean get() = prefs.getBoolean("haptic", true)
    val autoReconnect: Boolean get() = prefs.getBoolean("auto", true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("tv", Context.MODE_PRIVATE)
        secrets = SecureStore(prefs)
        installCrashReporter()
        Palette.dark = prefs.getBoolean("dark", true)
        tab = prefs.getInt("tab", 0).coerceIn(0, 3)
        tvIp = prefs.getString("ip", null).orEmpty()

        remote = SamsungRemote(
            onStatus = { status, message ->
                runOnUiThread {
                    tvStatus = status
                    tvMessage = message
                    onStatesChanged()
                }
            },
            onToken = { token -> if (tvIp.isNotEmpty()) secrets.put("token_$tvIp", token) }
        )
        if (tvIp.isEmpty()) tvMessage = "Aucune TV configurée : ouvre les paramètres"

        setupWindow()
        setContentView(buildRoot())
        root.requestApplyInsets()
        setTab(tab)
        showLastCrash()
    }

    /** Mémorise l'erreur d'un plantage pour l'afficher au lancement suivant (aucun jeton n'y figure). */
    private fun installCrashReporter() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val trace = android.util.Log.getStackTraceString(e).take(3500)
                prefs.edit().putString("last_crash", trace).commit()
            } catch (_: Exception) {
            }
            previous?.uncaughtException(t, e)
        }
    }

    private fun showLastCrash() {
        val trace = prefs.getString("last_crash", null) ?: return
        prefs.edit().remove("last_crash").apply()
        val tv = TextView(this).apply {
            text = trace
            textSize = 10f
            setTextIsSelectable(true)
            setPadding(Ui.dp(this@MainActivity, 14), Ui.dp(this@MainActivity, 10), Ui.dp(this@MainActivity, 14), 0)
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Le dernier lancement a échoué")
            .setView(android.widget.ScrollView(this).apply { addView(tv) })
            .setPositiveButton("Fermer", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        val force = prefs.getBoolean("force_reconnect", false)
        if (force) prefs.edit().remove("force_reconnect").apply()
        val idle = tvStatus == SamsungRemote.Status.DISCONNECTED || tvStatus == SamsungRemote.Status.ERROR
        if (tvIp.isNotEmpty() && idle && (autoReconnect || force)) connectTv(tvIp)
        refreshSoundbar()
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        remote.disconnect()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- plein écran

    @Suppress("DEPRECATION")
    private fun setupWindow() {
        val decor = window.decorView // installe la fenêtre avant tout réglage
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        if (Build.VERSION.SDK_INT >= 28) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = lp
        }
        val light = !Palette.dark
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            try {
                val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                decor.windowInsetsController?.setSystemBarsAppearance(if (light) mask else 0, mask)
            } catch (_: Exception) {
            }
        } else {
            var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            if (light) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            decor.systemUiVisibility = flags
        }
        decor.setBackgroundColor(Palette.bg)
    }

    // ---------------------------------------------------------------- interface

    @Suppress("DEPRECATION")
    private fun buildRoot(): View {
        val kit = Kit(this) { hapticOn }
        val side = Ui.dp(this, 10)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Palette.bg)
            setPadding(side, Ui.dp(this@MainActivity, 4), side, Ui.dp(this@MainActivity, 4))
            setOnApplyWindowInsetsListener { v, ins ->
                val l: Int
                val t: Int
                val r: Int
                val b: Int
                if (Build.VERSION.SDK_INT >= 30) {
                    val i = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                    l = i.left; t = i.top; r = i.right; b = i.bottom
                } else {
                    l = ins.systemWindowInsetLeft; t = ins.systemWindowInsetTop
                    r = ins.systemWindowInsetRight; b = ins.systemWindowInsetBottom
                }
                v.setPadding(side + l, Ui.dp(this@MainActivity, 4) + t, side + r, Ui.dp(this@MainActivity, 4) + b)
                ins
            }
        }

        // En-tête : marque, sous-titre, accès aux paramètres, état des deux appareils
        val title = FrameLayout(this)
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        titles.addView(TextView(this).apply {
            text = "SAMSUNG"
            textSize = 21f
            letterSpacing = 0.2f
            setTextColor(Palette.text)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        subtitle = TextView(this).apply {
            textSize = 14f
            setTextColor(Palette.text)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
        }
        titles.addView(subtitle)
        title.addView(titles, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val gear = kit.button(
            icon = R.drawable.ic_settings, shape = GlowButton.Shape.CIRCLE, desc = "Paramètres", fireOnUp = true
        ) { setTab(3) }
        title.addView(gear, FrameLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44), Gravity.END or Gravity.CENTER_VERTICAL))
        root.addView(title, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52)))

        chipTv = StatusChip(this).apply { setOnClickListener { setTab(0) } }
        chipSb = StatusChip(this).apply { setOnClickListener { setTab(1) } }
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        chips.addView(chipTv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        chips.addView(chipSb, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.2f))
        root.addView(chips, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 40)))

        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // Barre de navigation commune
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = Ui.cardBackground(this@MainActivity, 30)
            setPadding(Ui.dp(this@MainActivity, 4), Ui.dp(this@MainActivity, 4), Ui.dp(this@MainActivity, 4), Ui.dp(this@MainActivity, 4))
        }
        val items = listOf(
            Triple("Télévision", R.drawable.ic_remote, 0),
            Triple("Barre de son", R.drawable.ic_soundbar, 1),
            Triple("Sources", R.drawable.ic_source, 2),
            Triple("Paramètres", R.drawable.ic_settings, 3)
        )
        navButtons.clear()
        for ((label, icon, index) in items) {
            val b = kit.button(label, icon, shape = GlowButton.Shape.PILL, vertical = true, textSp = 11f, fireOnUp = true) {
                setTab(index)
            }
            navButtons.add(b)
            nav.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        }
        root.addView(nav, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 64)).apply {
            topMargin = Ui.dp(this@MainActivity, 4)
        })
        return root
    }

    fun setTab(index: Int) {
        tab = index
        prefs.edit().putInt("tab", index).apply()
        content.removeAllViews()
        val s: Screen = when (index) {
            0 -> TvScreen(this)
            1 -> SoundbarScreen(this)
            2 -> SourcesScreen(this)
            else -> SettingsScreen(this)
        }
        screen = s
        content.addView(s.view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        navButtons.forEachIndexed { i, b -> b.selectedLook = i == index }
        updateHeader()
        if (index == 1 || index == 2) refreshSoundbar()
    }

    fun refreshScreen() = setTab(tab)

    private fun onStatesChanged() {
        updateHeader()
        screen?.onState()
    }

    private fun updateHeader() {
        subtitle.text = when (tab) {
            0 -> "Télécommande Smart TV"
            1 -> "Barre de son HW-Q850D"
            2 -> "Sources"
            else -> "Paramètres"
        }
        val (tvText, tvDot) = when {
            tvIp.isEmpty() -> "TV Samsung (non configurée)" to 0xFF8A99AA.toInt()
            tvStatus == SamsungRemote.Status.CONNECTED -> "TV Samsung (connectée)" to Palette.ok
            tvStatus == SamsungRemote.Status.CONNECTING -> "TV Samsung (connexion…)" to Palette.warn
            tvStatus == SamsungRemote.Status.WAITING_APPROVAL -> "TV Samsung (accepte sur la TV)" to Palette.warn
            tvStatus == SamsungRemote.Status.ERROR -> "TV Samsung (injoignable)" to Palette.error
            else -> "TV Samsung (déconnectée)" to 0xFF8A99AA.toInt()
        }
        chipTv.text = tvText
        chipTv.dotColor = tvDot
        chipTv.active = tab == 0

        val (sbText, sbDot) = when (sbConn) {
            SbConn.CONNECTED -> "Barre de son (connectée)" to Palette.ok
            SbConn.CHECKING -> "Barre de son (vérification…)" to Palette.warn
            SbConn.NOT_CONFIGURED -> "Barre de son (non configurée)" to 0xFF8A99AA.toInt()
            SbConn.TOKEN_ERROR -> "Barre de son (jeton expiré)" to Palette.error
            SbConn.ERROR -> "Barre de son (hors ligne)" to Palette.error
        }
        chipSb.text = sbText
        chipSb.dotColor = sbDot
        chipSb.active = tab == 1
    }

    fun setDarkMode(dark: Boolean) {
        if (dark == Palette.dark) return
        prefs.edit().putBoolean("dark", dark).putBoolean("force_reconnect", true).apply()
        recreate()
    }

    // ---------------------------------------------------------------- disposition TV

    private val defaultOrder = listOf("power", "nav", "colors", "access", "extra", "media", "apps")

    fun loadTvOrder(): MutableList<String> {
        val saved = prefs.getString("order", null)?.split(",")
            ?.filter { it in defaultOrder }?.distinct().orEmpty()
        return (saved + defaultOrder.filter { it !in saved }).toMutableList()
    }

    fun hiddenTvSections(): Set<String> =
        prefs.getString("hidden", "")!!.split(",").filter { it in defaultOrder }.toSet()

    fun setTvSectionHidden(id: String, hidden: Boolean) {
        val h = hiddenTvSections().toMutableSet()
        if (hidden) h.add(id) else h.remove(id)
        prefs.edit().putString("hidden", h.joinToString(",")).apply()
    }

    fun moveTvSection(id: String, delta: Int) {
        val order = loadTvOrder()
        val i = order.indexOf(id)
        val j = i + delta
        if (i < 0 || j < 0 || j >= order.size) return
        val other = order[j]
        order[j] = order[i]
        order[i] = other
        prefs.edit().putString("order", order.joinToString(",")).apply()
    }

    // ---------------------------------------------------------------- TV

    fun connectTv(ip: String) {
        tvIp = ip
        prefs.edit().putString("ip", ip).apply()
        remote.connect(ip, secrets.get("token_$ip"))
        updateHeader()
    }

    private fun notConnected() {
        val idle = tvStatus == SamsungRemote.Status.DISCONNECTED || tvStatus == SamsungRemote.Status.ERROR
        if (tvIp.isEmpty()) {
            Ui.toast(this, "Aucune TV configurée : ouvre les paramètres")
        } else {
            Ui.toast(this, "TV non connectée : reconnexion en cours")
            if (idle) connectTv(tvIp)
        }
    }

    fun tvKey(code: String) {
        if (!remote.sendKey(code)) notConnected()
    }

    fun launchApp(appId: String) {
        if (!remote.launchApp(appId)) notConnected()
    }

    // ---------------------------------------------------------------- barre de son

    private fun creds(): Pair<String, String>? {
        val token = secrets.get("st_token") ?: return null
        val device = secrets.get("st_device") ?: return null
        return token to device
    }

    private fun markTokenError(message: String) {
        sbConn = SbConn.TOKEN_ERROR
        sbMessage = message
        onStatesChanged()
    }

    fun refreshSoundbar(done: ((String) -> Unit)? = null) {
        val c = creds()
        if (c == null) {
            sbConn = SbConn.NOT_CONFIGURED
            sbInfo = null
            sbMessage = "Non configurée"
            onStatesChanged()
            done?.invoke("Renseigne le jeton et l'identifiant de la barre de son")
            return
        }
        if (sbConn != SbConn.CONNECTED) {
            sbConn = SbConn.CHECKING
            updateHeader()
        }
        smartThings.status(c.first, c.second) { json, err ->
            runOnUiThread {
                if (json == null && err != null && err.contains("Trop de requêtes") && sbInfo != null) {
                    // limite de débit : on garde le dernier état connu, sans passer « hors ligne »
                    done?.invoke(err)
                } else if (json == null) {
                    sbInfo = null
                    sbMessage = err ?: "Erreur"
                    sbConn = if (sbMessage.startsWith("Jeton")) SbConn.TOKEN_ERROR else SbConn.ERROR
                    done?.invoke(sbMessage)
                } else {
                    val info = SoundbarInfo.parse(json)
                    sbInfo = info
                    sbConn = SbConn.CONNECTED
                    sbMessage = "Connectée"
                    done?.invoke(
                        "Connexion réussie · alimentation : ${info.power ?: "inconnue"} · volume : ${info.volume ?: "inconnu"}"
                    )
                }
                onStatesChanged()
            }
        }
    }

    private val sbRefreshTask = Runnable { refreshSoundbar() }

    /** Une seule relecture d'état, 1,5 s après la dernière commande (évite l'erreur 429). */
    private fun scheduleSbRefresh() {
        main.removeCallbacks(sbRefreshTask)
        main.postDelayed(sbRefreshTask, 1500)
    }

    private var lastSbCommand = 0L

    fun stCommand(capability: String, command: String, args: List<Any> = emptyList()) {
        val c = creds()
        if (c == null) {
            Ui.toast(this, "Barre de son non configurée : ouvre les paramètres")
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastSbCommand < 300) return   // anti-rebond : pas plus de ~3 commandes/s
        lastSbCommand = now
        smartThings.command(c.first, c.second, capability, command, args) { result ->
            runOnUiThread {
                if (result == "OK") {
                    scheduleSbRefresh()
                } else {
                    Ui.toast(this, result)
                    if (result.startsWith("Jeton")) markTokenError(result)
                }
            }
        }
    }

    fun stSetInput(name: String) = stCommand(sbInfo?.inputCap ?: "samsungvd.audioInputSource", "setInputSource", listOf(name))

    fun stSetSoundMode(mode: String) = stCommand("custom.soundmode", "setSoundMode", listOf(mode))

    /** Passe à la source suivante, parmi celles que la barre déclare elle-même. */
    fun stNextSource() {
        val c = creds()
        if (c == null) {
            Ui.toast(this, "Barre de son non configurée : ouvre les paramètres")
            return
        }
        smartThings.status(c.first, c.second) { json, err ->
            runOnUiThread {
                if (json == null) {
                    Ui.toast(this, err ?: "Erreur")
                    return@runOnUiThread
                }
                val info = SoundbarInfo.parse(json)
                if (info.inputs.isEmpty()) {
                    Ui.toast(this, "La barre n'expose pas la liste des sources (voir Diagnostic)")
                    return@runOnUiThread
                }
                val next = info.inputs[(info.inputs.indexOf(info.input) + 1) % info.inputs.size]
                Ui.toast(this, "Source : $next")
                stSetInput(next)
            }
        }
    }

    fun stNextSoundMode() {
        val info = sbInfo
        if (info == null || info.soundModes.isEmpty()) {
            Ui.toast(this, "Modes sonores non exposés par la HW-Q850D via SmartThings")
            return
        }
        val next = info.soundModes[(info.soundModes.indexOf(info.soundMode) + 1) % info.soundModes.size]
        stSetSoundMode(next)
    }

    /** Liste les fonctions réellement exposées par la barre. */
    fun diagnostic(done: (String) -> Unit) {
        val c = creds()
        if (c == null) {
            done("Renseigne d'abord le jeton et l'identifiant de la barre de son")
            return
        }
        smartThings.status(c.first, c.second) { json, err ->
            runOnUiThread {
                if (json == null) {
                    done(err ?: "Erreur")
                    return@runOnUiThread
                }
                val info = SoundbarInfo.parse(json)
                fun yn(b: Boolean) = if (b) "oui" else "non"
                val sb = StringBuilder()
                sb.append("Fonctions exposées : ").append(info.caps.sorted().joinToString(", ")).append("\n\n")
                sb.append("Alimentation : ").append(yn(info.power != null)).append("\n")
                sb.append("Volume : ").append(yn(info.volume != null)).append("\n")
                sb.append("Muet : ").append(yn(info.muted != null)).append("\n")
                sb.append("Lecture : ").append(yn(info.caps.contains("mediaPlayback"))).append("\n")
                sb.append("Piste suivante/précédente : ").append(yn(info.caps.contains("mediaTrackControl"))).append("\n")
                sb.append("Sources : ").append(if (info.inputs.isEmpty()) "non" else info.inputs.joinToString(", ")).append("\n")
                sb.append("Modes sonores : ").append(if (info.soundModes.isEmpty()) "non" else info.soundModes.joinToString(", "))
                done(sb.toString())
            }
        }
    }
}
