package com.optimum.telesamsung

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import android.widget.Toast
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Widget d'écran d'accueil : télécommande de la TV (touches essentielles).
 * Chaque appui ouvre brièvement une connexion à la TV avec le jeton déjà appairé dans l'application.
 */
class RemoteWidget : AppWidgetProvider() {

    companion object {
        const val ACTION = "com.optimum.telesamsung.WIDGET_KEY"

        private val BUTTONS = listOf(
        Triple(R.id.w_power, "KEY_POWER", 0),
        Triple(R.id.w_home, "KEY_HOME", 1),
        Triple(R.id.w_back, "KEY_RETURN", 2),
        Triple(R.id.w_mute, "KEY_MUTE", 3),
        Triple(R.id.w_volup, "KEY_VOLUP", 4),
        Triple(R.id.w_up, "KEY_UP", 5),
        Triple(R.id.w_chup, "KEY_CHUP", 6),
        Triple(R.id.w_source, "KEY_SOURCE", 7),
        Triple(R.id.w_left, "KEY_LEFT", 8),
        Triple(R.id.w_ok, "KEY_ENTER", 9),
        Triple(R.id.w_right, "KEY_RIGHT", 10),
        Triple(R.id.w_canal, "KEY_HDMI1", 11),
        Triple(R.id.w_voldown, "KEY_VOLDOWN", 12),
        Triple(R.id.w_down, "KEY_DOWN", 13),
        Triple(R.id.w_chdown, "KEY_CHDOWN", 14),
        Triple(R.id.w_menu, "KEY_MENU", 15)
        )
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_remote)
        for ((viewId, key, index) in BUTTONS) {
            val intent = Intent(context, RemoteWidget::class.java)
                .setAction(ACTION)
                .putExtra("key", key)
            val pi = PendingIntent.getBroadcast(
                context, index, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(viewId, pi)
        }
        for (id in ids) manager.updateAppWidget(id, views)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION) return
        val key = intent.getStringExtra("key") ?: return
        val pending = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                send(app, key)
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun say(context: Context, text: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
    }

    private fun send(context: Context, key: String) {
        val prefs = context.getSharedPreferences("tv", Context.MODE_PRIVATE)
        val ip = prefs.getString("ip", null).orEmpty()
        if (ip.isEmpty()) {
            say(context, "Aucune TV configurée : ouvre l'application")
            return
        }
        val token = SecureStore(prefs).get("token_$ip")
        if (token.isNullOrBlank()) {
            say(context, "TV non appairée : ouvre l'application")
            return
        }
        val done = CountDownLatch(1)
        var sent = false
        var lastMessage = ""
        lateinit var remote: SamsungRemote
        remote = SamsungRemote(
            onStatus = { status, message ->
                lastMessage = message
                when (status) {
                    SamsungRemote.Status.CONNECTED -> {
                        sent = remote.sendKey(key)
                        done.countDown()
                    }
                    SamsungRemote.Status.ERROR, SamsungRemote.Status.WAITING_APPROVAL -> done.countDown()
                    else -> {}
                }
            },
            onToken = { }
        )
        remote.connect(ip, token)
        done.await(8, TimeUnit.SECONDS)
        if (sent) Thread.sleep(300)
        remote.disconnect()
        if (!sent) say(context, "Widget : " + lastMessage.ifBlank { "pas de réponse de la TV (délai dépassé)" })
    }
}
