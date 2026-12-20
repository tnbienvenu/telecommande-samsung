package com.optimum.telesamsung

import org.json.JSONObject

enum class SbConn { NOT_CONFIGURED, CHECKING, CONNECTED, TOKEN_ERROR, ERROR }

/** État réel de la barre de son, lu depuis SmartThings. */
class SoundbarInfo(
    val power: String?,
    val volume: Int?,
    val muted: Boolean?,
    val input: String?,
    val inputs: List<String>,
    val soundMode: String?,
    val soundModes: List<String>,
    val playback: String?,
    val caps: Set<String>
) {
    /** Capacité qui porte réellement le choix de source (standard ou Samsung). */
    val inputCap: String get() =
        if ("mediaInputSource" in caps) "mediaInputSource" else "samsungvd.audioInputSource"

    val isOn: Boolean? get() = power?.let { it == "on" }

    /** Cherche un mode sonore réellement exposé dont le nom contient l'un des mots donnés. */
    fun findMode(vararg keys: String): String? =
        soundModes.firstOrNull { m -> keys.any { m.contains(it, ignoreCase = true) } }

    fun findInput(vararg keys: String): String? =
        inputs.firstOrNull { m -> keys.any { m.contains(it, ignoreCase = true) } }

    companion object {
        private fun JSONObject.attr(cap: String, attr: String): Any? =
            optJSONObject(cap)?.optJSONObject(attr)?.opt("value")

        private fun JSONObject.list(cap: String, attr: String): List<String> {
            val arr = optJSONObject(cap)?.optJSONObject(attr)?.optJSONArray("value") ?: return emptyList()
            return (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        }

        fun parse(status: JSONObject): SoundbarInfo {
            val main = status.optJSONObject("components")?.optJSONObject("main") ?: JSONObject()
            val vol = (main.attr("audioVolume", "volume") as? Number)?.toInt()
            val mute = (main.attr("audioMute", "mute") as? String)?.let { it == "muted" }
            val caps = main.keys().asSequence().toSet()
            val mode = main.optJSONObject("custom.soundmode")
            return SoundbarInfo(
                power = main.attr("switch", "switch") as? String,
                volume = vol,
                muted = mute,
                input = (main.attr("mediaInputSource", "inputSource")
                    ?: main.attr("samsungvd.audioInputSource", "inputSource")) as? String,
                inputs = main.list("mediaInputSource", "supportedInputSources")
                    .ifEmpty { main.list("samsungvd.audioInputSource", "supportedInputSources") },
                soundMode = mode?.optJSONObject("soundMode")?.optString("value")?.takeIf { it.isNotBlank() },
                soundModes = main.list("custom.soundmode", "supportedSoundModes"),
                playback = main.attr("mediaPlayback", "playbackStatus") as? String,
                caps = caps
            )
        }
    }
}
