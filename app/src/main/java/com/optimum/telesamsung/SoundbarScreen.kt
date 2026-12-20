package com.optimum.telesamsung

import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class SoundbarScreen(private val a: MainActivity) : Screen {

    private val kit = Kit(a) { a.hapticOn }
    override val view: View

    private val noSt = "Non exposé par la HW-Q850D via SmartThings"
    private val noBt = "Le Bluetooth ne peut pas être piloté par une application tierce"

    private lateinit var mute: GlowButton
    private lateinit var unmute: GlowButton
    private lateinit var on: GlowButton
    private lateinit var off: GlowButton
    private lateinit var soundModeBtn: GlowButton
    private lateinit var surround: GlowButton
    private lateinit var voice: GlowButton
    private lateinit var info: GlowButton
    private lateinit var pad: PadView
    private lateinit var bass: RockerView
    private lateinit var slider: SeekBar
    private lateinit var level: TextView
    private val modeBtns = LinkedHashMap<String, Pair<GlowButton, Array<String>>>()
    private var dragging = false

    init {
        view = kit.scroll(build())
        onState()
    }

    private fun modeButton(label: String, icon: Int, vararg keys: String): GlowButton {
        val b = kit.button(label, icon, vertical = true, textSp = 11f, reason = noSt)
        modeBtns[label] = b to arrayOf(*keys)
        return b
    }

    private fun build(): View {
        val col = FitColumn(a).apply { setPadding(Ui.dp(a, 4), Ui.dp(a, 2), Ui.dp(a, 4), Ui.dp(a, 6)) }

        // Alimentation et accès rapides
        off = kit.button(
            icon = R.drawable.ic_power, shape = GlowButton.Shape.CIRCLE, fill = Palette.power,
            desc = "Éteindre"
        ) { a.stCommand("switch", "off") }
        on = kit.button("Allumer", R.drawable.ic_power, shape = GlowButton.Shape.PILL, glow = true, textSp = 12f) {
            a.stCommand("switch", "on")
        }
        val source = kit.button("Source", R.drawable.ic_source, vertical = true, textSp = 11f) { a.stNextSource() }
        info = kit.button("Info", R.drawable.ic_info, vertical = true, textSp = 11f, reason = noSt)
        col.addRow(kit.row(6, off to 1f, on to 2.2f, source to 1.3f, info to 1.3f), 52, 0.8f, 4)

        soundModeBtn = kit.button("Sound Mode", R.drawable.ic_tune, vertical = true, textSp = 11f, reason = noSt) {
            a.stNextSoundMode()
        }
        surround = kit.button("Surround", R.drawable.ic_surround, vertical = true, textSp = 11f, reason = noSt)
        voice = kit.button("Voice Enhance", R.drawable.ic_voice, vertical = true, textSp = 11f, reason = noSt)
        col.addRow(kit.row(6, soundModeBtn to 1f, surround to 1f, voice to 1f), 50, 0.7f, 6)

        // Volume | pavé de lecture | caisson de basses
        val vol = RockerView(a).apply {
            label = "Vol"
            iconRes = R.drawable.ic_volume
            repeat = false
            onPlus = { a.stCommand("audioVolume", "volumeUp") }
            onMinus = { a.stCommand("audioVolume", "volumeDown") }
            haptic = { a.hapticOn }
        }
        bass = RockerView(a).apply {
            label = "Bass"
            repeat = false
            reason = noSt
            haptic = { a.hapticOn }
        }
        pad = PadView(a).apply {
            setIcon(0, R.drawable.ic_playpause)
            setIcon(1, R.drawable.ic_next)
            setIcon(2, R.drawable.ic_stop)
            setIcon(3, R.drawable.ic_prev)
            setIcon(4, R.drawable.ic_play)
            repeatArrows = false
            actions[0] = { a.stCommand("mediaPlayback", "pause") }
            actions[1] = { a.stCommand("mediaTrackControl", "nextTrack") }
            actions[2] = { a.stCommand("mediaPlayback", "stop") }
            actions[3] = { a.stCommand("mediaTrackControl", "previousTrack") }
            actions[4] = { a.stCommand("mediaPlayback", "play") }
            haptic = { a.hapticOn }
        }
        col.addRow(kit.row(2, vol to 1f, pad to 2.4f, bass to 1f), 150, 3f, 6)

        // Muet, réactivation du son, Bluetooth
        mute = kit.button("Muet", R.drawable.ic_mute, shape = GlowButton.Shape.PILL, textSp = 12f) {
            a.stCommand("audioMute", "mute")
        }
        unmute = kit.button("Réactiver le son", R.drawable.ic_volume, shape = GlowButton.Shape.PILL, textSp = 11f) {
            a.stCommand("audioMute", "unmute")
        }
        val bt = kit.button("Bluetooth", R.drawable.ic_bluetooth, shape = GlowButton.Shape.PILL, textSp = 12f, reason = noBt)
        col.addRow(kit.row(8, mute to 1f, unmute to 1.2f, bt to 1f), 40, 0.5f, 4)

        // Curseur de volume
        col.addRow(volumeSlider(), 40, 0.45f, 4)

        // Modes sonores
        col.addRow(
            kit.row(
                6,
                modeButton("Standard", R.drawable.ic_tune, "standard") to 1f,
                modeButton("Cinéma", R.drawable.ic_film, "movie", "cinema", "cinéma") to 1f,
                modeButton("Musique", R.drawable.ic_music, "music") to 1f,
                modeButton("Voix", R.drawable.ic_voice, "voice", "clear") to 1f,
                modeButton("Nuit", R.drawable.ic_moon, "night") to 1f
            ), 52, 0.75f, 6
        )
        col.addRow(
            kit.row(
                6,
                modeButton("Adaptive Sound", R.drawable.ic_adaptive, "adaptive") to 1f,
                modeButton("Game Mode", R.drawable.ic_game, "game") to 1f,
                modeButton("SpaceFit Sound", R.drawable.ic_spacefit, "spacefit", "space") to 1f,
                kit.button("Dolby Atmos", R.drawable.ic_surround, vertical = true, textSp = 10f,
                    reason = "Indicateur du format détecté : non exposé par SmartThings") to 1f,
                kit.button("DTS:X", R.drawable.ic_surround, vertical = true, textSp = 10f,
                    reason = "Indicateur du format détecté : non exposé par SmartThings") to 1f
            ), 52, 0.75f, 6
        )

        // Niveaux des canaux, égaliseur
        val chans = LinearLayout(a).apply {
            background = Ui.cardBackground(a, 18)
            setPadding(Ui.dp(a, 6), Ui.dp(a, 5), Ui.dp(a, 6), Ui.dp(a, 5))
            gravity = Gravity.CENTER_VERTICAL
            addView(
                kit.text("Canaux", 11f, Palette.text2, true, Gravity.CENTER),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f)
            )
            val items = listOf("Avant", "Centre", "Arrière", "Haut", "Caisson")
            items.forEach {
                addView(
                    kit.button(it, shape = GlowButton.Shape.PILL, textSp = 10f, reason = noSt),
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                        setMargins(Ui.dp(a, 2), 0, Ui.dp(a, 2), 0)
                    }
                )
            }
        }
        col.addRow(chans, 48, 0.6f, 6)
        val eq = kit.row(
            6,
            kit.button("Égaliseur", R.drawable.ic_tune, textSp = 12f, reason = noSt) to 1.4f,
            kit.button("Basses", shape = GlowButton.Shape.PILL, textSp = 11f, reason = noSt) to 1f,
            kit.button("Médiums", shape = GlowButton.Shape.PILL, textSp = 11f, reason = noSt) to 1f,
            kit.button("Aigus", shape = GlowButton.Shape.PILL, textSp = 11f, reason = noSt) to 1f
        )
        col.addRow(eq, 44, 0.55f, 6)
        return col
    }

    private fun volumeSlider(): View {
        val box = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.cardBackground(a, 18)
            setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 12), 0)
        }
        slider = SeekBar(a).apply {
            max = 100
            progressTintList = ColorStateList.valueOf(Palette.halo)
            thumbTintList = ColorStateList.valueOf(Palette.accent)
            progressBackgroundTintList = ColorStateList.valueOf(Palette.alpha(Palette.border, 160))
            isEnabled = false
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                    if (fromUser) level.text = p.toString()
                }

                override fun onStartTrackingTouch(s: SeekBar) {
                    dragging = true
                }

                override fun onStopTrackingTouch(s: SeekBar) {
                    dragging = false
                    a.stCommand("audioVolume", "setVolume", listOf(s.progress))
                }
            })
        }
        level = kit.text("—", 15f, Palette.text, true, Gravity.CENTER)
        box.addView(kit.text("Volume", 12f, Palette.text2, true))
        box.addView(slider, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = Ui.dp(a, 8); marginEnd = Ui.dp(a, 8)
        })
        box.addView(level, LinearLayout.LayoutParams(Ui.dp(a, 38), ViewGroup.LayoutParams.WRAP_CONTENT))
        return box
    }

    override fun onState() {
        val i = a.sbInfo
        val connected = a.sbConn == SbConn.CONNECTED && i != null

        // Volume réel
        val vol = i?.volume
        slider.isEnabled = connected && vol != null
        if (!dragging) {
            if (vol != null) {
                slider.progress = vol.coerceIn(0, 100)
                level.text = vol.toString()
            } else {
                level.text = "—"
            }
        }

        // Alimentation : l'état réel met en évidence l'action déjà active
        on.selectedLook = connected && i?.isOn == true
        off.glow = connected && i?.isOn == false
        mute.selectedLook = connected && i?.muted == true
        unmute.selectedLook = connected && i?.muted == false

        // Pavé de lecture : suivi de piste seulement si la capacité existe
        val track = i != null && i.caps.contains("mediaTrackControl")
        pad.reasons[1] = if (!connected || track) null else "Piste suivante : non exposée par la barre"
        pad.reasons[3] = if (!connected || track) null else "Piste précédente : non exposée par la barre"
        pad.invalidate()

        // Modes sonores réellement exposés
        val modes = i?.soundModes.orEmpty()
        soundModeBtn.reason = if (modes.isEmpty()) noSt else null
        for ((_, pair) in modeBtns) {
            val (btn, keys) = pair
            val real = i?.findMode(*keys)
            btn.reason = if (real == null) noSt else null
            btn.selectedLook = real != null && real.equals(i?.soundMode, ignoreCase = true)
            btn.onPress = { if (real != null) a.stSetSoundMode(real) }
        }
        val sur = i?.findMode("surround")
        surround.reason = if (sur == null) noSt else null
        surround.selectedLook = sur != null && sur.equals(i?.soundMode, ignoreCase = true)
        surround.onPress = { if (sur != null) a.stSetSoundMode(sur) }
        val voc = i?.findMode("voice", "clear")
        voice.reason = if (voc == null) noSt else null
        voice.onPress = { if (voc != null) a.stSetSoundMode(voc) }
    }
}
