package com.optimum.telesamsung

import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Client WebSocket pour les Samsung Smart TV Tizen (2016 et plus récentes).
 * Port 8002 (wss). La TV utilise un certificat auto-signé, d'où le TrustManager permissif,
 * limité ici au réseau local de la TV.
 */
class SamsungRemote(
    private val onStatus: (Status, String) -> Unit,
    private val onToken: (String) -> Unit
) {
    enum class Status { DISCONNECTED, CONNECTING, WAITING_APPROVAL, CONNECTED, ERROR }

    private var socket: WebSocket? = null

    private val client: OkHttpClient by lazy {
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val ssl = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustAll), SecureRandom())
        }
        OkHttpClient.Builder()
            .sslSocketFactory(ssl.socketFactory, trustAll)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }

    val isConnected: Boolean get() = socket != null && connected

    @Volatile
    private var connected = false

    fun connect(ip: String, token: String?) {
        disconnect()
        onStatus(Status.CONNECTING, "Connexion à $ip…")
        val name = Base64.encodeToString("TelecommandeOA".toByteArray(), Base64.NO_WRAP)
        val tokenPart = if (token.isNullOrBlank()) "" else "&token=$token"
        val url = "wss://$ip:8002/api/v2/channels/samsung.remote.control?name=$name$tokenPart"
        val request = Request.Builder().url(url).build()

        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (token.isNullOrBlank()) {
                    onStatus(Status.WAITING_APPROVAL, "Accepte la demande sur l'écran de la TV")
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val json = JSONObject(text)
                    when (json.optString("event")) {
                        "ms.channel.connect" -> {
                            connected = true
                            json.optJSONObject("data")?.optString("token")
                                ?.takeIf { it.isNotBlank() }
                                ?.let(onToken)
                            onStatus(Status.CONNECTED, "Connecté à $ip")
                        }
                        "ms.channel.timeOut" ->
                            onStatus(Status.ERROR, "Demande non acceptée sur la TV (délai dépassé)")
                        "ms.error" ->
                            onStatus(Status.ERROR, "Erreur TV : " + json.optJSONObject("data")?.optString("message"))
                    }
                } catch (_: Exception) {
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                connected = false
                onStatus(Status.DISCONNECTED, "Déconnecté")
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                connected = false
                onStatus(
                    Status.ERROR,
                    "Connexion impossible (${t.message ?: "erreur réseau"}). " +
                        "Vérifie l'IP, que la TV est allumée et sur le même Wi-Fi."
                )
            }
        })
    }

    fun disconnect() {
        connected = false
        socket?.close(1000, null)
        socket = null
    }

    fun sendKey(key: String): Boolean {
        val payload = JSONObject()
            .put("method", "ms.remote.control")
            .put(
                "params", JSONObject()
                    .put("Cmd", "Click")
                    .put("DataOfCmd", key)
                    .put("Option", "false")
                    .put("TypeOfRemote", "SendRemoteKey")
            )
        return socket?.send(payload.toString()) ?: false
    }

    fun launchApp(appId: String): Boolean {
        val payload = JSONObject()
            .put("method", "ms.channel.emit")
            .put(
                "params", JSONObject()
                    .put("event", "ed.apps.launch")
                    .put("to", "host")
                    .put(
                        "data", JSONObject()
                            .put("action_type", "DEEP_LINK")
                            .put("appId", appId)
                    )
            )
        return socket?.send(payload.toString()) ?: false
    }
}
