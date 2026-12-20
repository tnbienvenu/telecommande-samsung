package com.optimum.telesamsung

import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Pilotage d'un appareil Samsung (barre de son HW-Q850D) via l'API cloud SmartThings.
 * Nécessite un jeton SmartThings et l'identifiant de l'appareil.
 * Les rappels sont appelés hors du thread principal.
 */
class SmartThingsClient {
    private val http = OkHttpClient()
    private val base = "https://api.smartthings.com/v1"
    private val json = "application/json".toMediaType()

    data class Device(val id: String, val name: String)

    fun listDevices(token: String, done: (List<Device>?, String?) -> Unit) {
        val req = Request.Builder().url("$base/devices")
            .header("Authorization", "Bearer $token").build()
        http.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) =
                done(null, "Réseau : ${e.message}")

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = it.body?.string().orEmpty()
                    if (!it.isSuccessful) {
                        done(null, errorText(it.code))
                        return
                    }
                    try {
                        val items: JSONArray = JSONObject(body).optJSONArray("items") ?: JSONArray()
                        val list = (0 until items.length()).map { i ->
                            val o = items.getJSONObject(i)
                            val label = o.optString("label").ifBlank { o.optString("name") }
                            Device(o.getString("deviceId"), label)
                        }
                        done(list, null)
                    } catch (e: Exception) {
                        done(null, "Réponse illisible")
                    }
                }
            }
        })
    }

    fun command(
        token: String,
        deviceId: String,
        capability: String,
        command: String,
        arguments: List<Any> = emptyList(),
        done: (String) -> Unit
    ) {
        val payload = JSONObject().put(
            "commands", JSONArray().put(
                JSONObject()
                    .put("component", "main")
                    .put("capability", capability)
                    .put("command", command)
                    .put("arguments", JSONArray(arguments))
            )
        )
        val req = Request.Builder().url("$base/devices/$deviceId/commands")
            .header("Authorization", "Bearer $token")
            .post(payload.toString().toRequestBody(json)).build()
        http.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = done("Réseau : ${e.message}")
            override fun onResponse(call: Call, response: Response) {
                response.use { done(if (it.isSuccessful) "OK" else errorText(it.code)) }
            }
        })
    }

    /** Lit l'état complet de l'appareil (capacités, source courante, etc.). */
    fun status(token: String, deviceId: String, done: (JSONObject?, String?) -> Unit) {
        val req = Request.Builder().url("$base/devices/$deviceId/status")
            .header("Authorization", "Bearer $token").build()
        http.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = done(null, "Réseau : ${e.message}")
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = it.body?.string().orEmpty()
                    if (!it.isSuccessful) {
                        done(null, errorText(it.code))
                        return
                    }
                    try {
                        done(JSONObject(body), null)
                    } catch (e: Exception) {
                        done(null, "Réponse illisible")
                    }
                }
            }
        })
    }

    private fun errorText(code: Int) = when (code) {
        401, 403 -> "Jeton refusé ou expiré : génère-en un nouveau"
        404 -> "Appareil introuvable : vérifie l'identifiant"
        429 -> "Trop de requêtes SmartThings : patiente quelques secondes"
        else -> "Erreur SmartThings ($code)"
    }
}
