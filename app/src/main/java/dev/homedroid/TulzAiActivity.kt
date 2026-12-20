package dev.homedroid

import android.app.AlertDialog
import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** Native @ Tulz Ai device configuration and health view. */
class TulzAiActivity : MobileActivity() {
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var page: LinearLayout
    private lateinit var registry: TulzAiDevices
    private val status = linkedMapOf<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registry = TulzAiDevices(this)
        page = design.page(TulzAiActivity::class.java, "@ Tulz Ai", maxWidth = 900)
        render()
    }

    private fun render() {
        page.removeAllViews()
        page.addView(design.banner(Tone.Primary, Icon.Sparkle, "Your private AI network",
            "One command centre. Dedicated AI, device and trading workers. Connected over your private network.").view)
        page.addView(design.header("Device network"))
        page.addView(design.text("Configure each device endpoint, then test its /health API. Pairing and worker credentials remain separate.",
            TypeStyle.BodyMedium, design.p.onSurfaceVariant), design.lp(start = Space.LG, end = Space.LG, bottom = Space.SM))
        val group = design.group(page)
        registry.all().forEach { device ->
            val detail = buildString {
                append(device.role.uppercase().replace('_', ' '))
                append(" · ")
                append(status[device.id] ?: if (device.endpoint.isBlank()) "Endpoint not configured" else "Not tested")
                if (device.endpoint.isNotBlank()) append("\n").append(device.endpoint)
            }
            val icon = when (device.role) {
                TulzAiCore.ROLE_CENTRAL -> Icon.Server
                TulzAiCore.ROLE_INFERENCE -> Icon.Sparkle
                TulzAiCore.ROLE_TRADING -> Icon.Activity
                else -> Icon.Phone
            }
            group.item(design.listRow(icon, device.displayName, detail, value = "Configure") { editDevice(device.id) }.view)
        }
        group.item(design.listRow(Icon.Refresh, "Test all configured workers", "Check each endpoint's /health response") { testAll() }.view)
        page.addView(design.header("Safety by design"))
        val safety = design.group(page)
        safety.item(design.listRow(Icon.Shield, "Approval-gated actions", "Trading, transfers, installs and destructive actions require explicit approval.").view)
        safety.item(design.listRow(Icon.Lock, "Private by default", "Keep worker APIs on Tailscale or another trusted private network. Never publish them openly.").view)
        safety.item(design.listRow(Icon.Layers, "HomeDroid features preserved", "This is an additive control layer; existing server, modules and cluster features remain available.").view)
    }

    private fun editDevice(id: String) {
        val device = registry.all().firstOrNull { it.id == id } ?: return
        val field = EditText(this).apply {
            setSingleLine(true); hint = "http://100.x.x.x:8081"; setText(device.endpoint); setSelection(text.length)
        }
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(design.dp(20), design.dp(8), design.dp(20), 0)
            addView(field)
            addView(design.text("Use the worker's existing base URL. Do not enter passwords or API tokens.", TypeStyle.BodySmall, design.p.onSurfaceVariant))
        }
        AlertDialog.Builder(this).setTitle("Configure ${device.displayName}").setView(wrap)
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Clear") { _, _ ->
                registry.save(device.copy(endpoint = "", paired = false, state = TulzAiCore.STATE_UNKNOWN))
                status.remove(id); render()
            }
            .setPositiveButton("Save & test") { _, _ ->
                val endpoint = TulzAiCore.normalizeEndpoint(field.text.toString())
                if (endpoint == null) design.snackbar("Enter a valid HTTP or HTTPS endpoint")
                else if (registry.save(device.copy(endpoint = endpoint, state = TulzAiCore.STATE_UNKNOWN))) test(device.copy(endpoint = endpoint))
                else design.snackbar("Could not save this endpoint")
            }.show()
    }

    private fun testAll() {
        val devices = registry.all().filter { it.endpoint.isNotBlank() }
        if (devices.isEmpty()) design.snackbar("Configure a device endpoint first") else devices.forEach(::test)
    }

    private fun test(device: TulzAiCore.Device) {
        status[device.id] = "Checking…"; render()
        io.execute {
            val result = try {
                val connection = (URL(device.endpoint.trimEnd('/') + "/health").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3500; readTimeout = 3500; requestMethod = "GET"; instanceFollowRedirects = false
                }
                try {
                    val code = connection.responseCode
                    if (code in 200..299) "Online · HTTP $code" else "Responded · HTTP $code"
                } finally { connection.disconnect() }
            } catch (e: Exception) { "Unreachable · " + (e.message ?: e.javaClass.simpleName).take(90) }
            runOnUiThread {
                status[device.id] = result
                registry.all().firstOrNull { it.id == device.id }?.let { current ->
                    registry.save(current.copy(state = if (result.startsWith("Online")) TulzAiCore.STATE_ONLINE else TulzAiCore.STATE_OFFLINE,
                        lastSeenEpochMs = if (result.startsWith("Online")) System.currentTimeMillis() else current.lastSeenEpochMs))
                }
                render()
            }
        }
    }

    override fun onDestroy() { io.shutdownNow(); super.onDestroy() }
}
