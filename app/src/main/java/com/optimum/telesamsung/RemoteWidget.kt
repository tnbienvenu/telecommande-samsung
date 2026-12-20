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
        Triple(R.id.w_power, "key", "KEY_POWER"),
        Triple(R.id.w_home, "key", "KEY_HOME"),
        Triple(R.id.w_back, "key", "KEY_RETURN"),
        Triple(R.id.w_mute, "key", "KEY_MUTE"),
        Triple(R.id.w_volup, "key", "KEY_VOLUP"),
        Triple(R.id.w_up, "key", "KEY_UP"),
        Triple(R.id.w_chup, "key", "KEY_CHUP"),
        Triple(R.id.w_source, "key", "KEY_SOURCE"),
        Triple(R.id.w_left, "key", "KEY_LEFT"),
        Triple(R.id.w_ok, "key", "KEY_ENTER"),
        Triple(R.id.w_right, "key", "KEY_RIGHT"),
        Triple(R.id.w_guide, "key", "KEY_GUIDE"),
        Triple(R.id.w_voldown, "key", "KEY_VOLDOWN"),
        Triple(R.id.w_down, "key", "KEY_DOWN"),
        Triple(R.id.w_chdown, "key", "KEY_CHDOWN"),
        Triple(R.id.w_menu, "key", "KEY_MENU"),
        Triple(R.id.w_canal, "key", "KEY_HDMI1"),
        Triple(R.id.w_youtube, "app", "111299001912"),
        Triple(R.id.w_netflix, "app", "11101200001"),
        Triple(R.id.w_rew, "key", "KEY_REWIND"),
        Triple(R.id.w_play, "key", "KEY_PLAY"),
        Triple(R.id.w_pause, "key", "KEY_PAUSE"),
        Triple(R.id.w_stop, "key", "KEY_STOP"),
        Triple(R.id.w_ff, "key", "KEY_FF")
        )
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_remote)
        BUTTONS.forEachIndexed { index, (viewId, type, value) ->
            val intent = Intent(context, RemoteWidget::class.java)
                .setAction(ACTION)
                .putExtra(type, value)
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
        val key = intent.getStringExtra("key")
        val appId = intent.getStringExtra("app")
        if (key == null && appId == null) return
        val pending = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                send(app, key, appId)
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun say(context: Context, text: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
    }

    private fun send(context: Context, key: String?, appId: String?) {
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
                        sent = if (appId != null) remote.launchApp(appId) else remote.sendKey(key ?: "")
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
