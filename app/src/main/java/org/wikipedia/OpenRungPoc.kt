package org.wikipedia

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.Request
import org.openrung.sdk.OpenRung
import org.openrung.sdk.OpenRungConfig
import org.openrung.sdk.OpenRungMode
import org.wikipedia.dataclient.okhttp.OkHttpConnectionFactory

/**
 * Proof-of-concept glue for the OpenRung SDK. Everything the fork adds, apart from the
 * call sites, is in this file.
 *
 * Mode control (debug): adb shell am broadcast -a org.wikipedia.OPENRUNG_MODE --es mode auto|always|off
 * The mode is kept across process starts. Exit address check: adb shell am broadcast -a org.wikipedia.OPENRUNG_PROBE
 * State and engine lines: adb logcat -s OpenRungPoc
 */
object OpenRungPoc {
    /** The app's usage reports (Event Platform and Test Kitchen) are not sent from this fork. */
    val SEND_USAGE_REPORTS = false

    private const val TAG = "OpenRungPoc"
    private const val PREFS = "openrung_poc"
    private const val KEY_MODE = "mode"
    private const val ACTION_MODE = "org.wikipedia.OPENRUNG_MODE"
    private const val ACTION_PROBE = "org.wikipedia.OPENRUNG_PROBE"

    private const val SENDER_PERMISSION = "android.permission.DUMP"

    // A wildcard does not match its own suffix: the app uses the bare "wikipedia.org" for its
    // default site and the bare "wikimedia.org" for the metrics API (page history).
    private val HOSTS = listOf("wikipedia.org", "*.wikipedia.org", "wikimedia.org", "*.wikimedia.org")

    fun start(app: Application) {
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        apply(app, parse(prefs.getString(KEY_MODE, null)) ?: OpenRungMode.AUTO)

        // The switch is a test aid: debug builds only, and only for a sender that holds a permission
        // the adb shell has and an installed app cannot get.
        if (BuildConfig.DEBUG) {
            registerSwitch(app, prefs)
        }

        CoroutineScope(Dispatchers.Main).launch {
            OpenRung.state.collect {
                Log.i(TAG, "state: $it")
                Toast.makeText(app, "OpenRung: $it", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun registerSwitch(app: Application, prefs: SharedPreferences) {
        ContextCompat.registerReceiver(app, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == ACTION_PROBE) {
                    CoroutineScope(Dispatchers.IO).launch { probe() }
                    return
                }
                val mode = parse(intent.getStringExtra(KEY_MODE)) ?: return
                // Off the main thread: closing a pooled TLS connection writes to the network.
                CoroutineScope(Dispatchers.IO).launch {
                    prefs.edit().putString(KEY_MODE, mode.name).commit()
                    apply(app, mode)
                    // Pooled connections keep the path they were opened on, and evictAll() closes
                    // idle ones only. So the calls in flight are cancelled first (the clients made
                    // with newBuilder() share the dispatcher and the pool), and the pool is evicted
                    // until the connections they held have fallen idle and gone.
                    val client = OkHttpConnectionFactory.client
                    client.dispatcher.cancelAll()
                    for (attempt in 1..20) {
                        client.connectionPool.evictAll()
                        if (client.connectionPool.connectionCount() == 0) break
                        delay(100)
                    }
                    Log.i(TAG, "mode switch: ${client.connectionPool.connectionCount()} pooled connection(s) left")
                }
            }
        }, IntentFilter(ACTION_MODE).apply { addAction(ACTION_PROBE) }, SENDER_PERMISSION, null, ContextCompat.RECEIVER_EXPORTED)
    }

    private fun apply(app: Application, mode: OpenRungMode) {
        val started = OpenRung.start(app, OpenRungConfig(hosts = HOSTS, mode = mode, telemetry = false) { Log.i(TAG, it) })
        Log.i(TAG, "start: mode=$mode started=$started")
    }

    // Asks a declared host, through the app's shared client, which address the request came from:
    // for a reader who is not logged in, the API's user name is that address.
    private fun probe() {
        val request = Request.Builder().url("https://en.wikipedia.org/w/api.php?action=query&meta=userinfo&format=json")
            .cacheControl(OkHttpConnectionFactory.CACHE_CONTROL_FORCE_NETWORK).build()
        val result = runCatching { OkHttpConnectionFactory.client.newCall(request).execute().use { it.body.string() } }
        Log.i(TAG, "probe: state=${OpenRung.state.value} ${result.getOrElse { it.toString() }}")
    }

    private fun parse(mode: String?) = OpenRungMode.entries.firstOrNull { it.name.equals(mode, ignoreCase = true) }
}
