package dev.homedroid

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local, non-secret @ Tulz Ai device registry.
 *
 * Endpoints and display metadata are stored in this app's private preferences. Pairing
 * certificates and credentials remain owned by Cluster/SecretStore and are never copied here.
 */
class TulzAiDevices(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("tulz_ai_devices", Context.MODE_PRIVATE)

    @Synchronized
    fun all(): List<TulzAiCore.Device> {
        val raw = prefs.getString(KEY_DEVICES, null) ?: return TulzAiCore.presets()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val role = TulzAiCore.normalizeRole(item.optString("role")) ?: continue
                    val id = item.optString("id").trim()
                    val name = item.optString("displayName").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    add(
                        TulzAiCore.Device(
                            id = id,
                            displayName = name,
                            role = role,
                            endpoint = TulzAiCore.normalizeEndpoint(item.optString("endpoint")).orEmpty(),
                            state = TulzAiCore.sanitizeState(item.optString("state")),
                            paired = item.optBoolean("paired", false),
                            lastSeenEpochMs = item.optLong("lastSeenEpochMs", 0L).coerceAtLeast(0L),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            TulzAiCore.presets()
        }
    }

    /** Saves a device's non-secret configuration. Invalid endpoints are rejected, not silently stored. */
    @Synchronized
    fun save(device: TulzAiCore.Device): Boolean {
        val role = TulzAiCore.normalizeRole(device.role) ?: return false
        val endpoint = if (device.endpoint.isBlank()) "" else TulzAiCore.normalizeEndpoint(device.endpoint) ?: return false
        if (device.id.isBlank() || device.id.length > 80 || device.displayName.isBlank() || device.displayName.length > 100) return false
        val devices = all().filterNot { it.id == device.id }.toMutableList()
        devices += device.copy(
            id = device.id.trim(),
            displayName = device.displayName.trim(),
            role = role,
            endpoint = endpoint,
            state = TulzAiCore.sanitizeState(device.state),
            lastSeenEpochMs = device.lastSeenEpochMs.coerceAtLeast(0L),
        )
        return prefs.edit().putString(KEY_DEVICES, JSONArray().apply {
            devices.forEach { d ->
                put(JSONObject()
                    .put("id", d.id)
                    .put("displayName", d.displayName)
                    .put("role", d.role)
                    .put("endpoint", d.endpoint)
                    .put("state", d.state)
                    .put("paired", d.paired)
                    .put("lastSeenEpochMs", d.lastSeenEpochMs))
            }
        }.toString()).commit()
    }

    @Synchronized
    fun remove(id: String): Boolean {
        val devices = all().filterNot { it.id == id }
        return prefs.edit().putString(KEY_DEVICES, JSONArray().apply {
            devices.forEach { d ->
                put(JSONObject()
                    .put("id", d.id)
                    .put("displayName", d.displayName)
                    .put("role", d.role)
                    .put("endpoint", d.endpoint)
                    .put("state", d.state)
                    .put("paired", d.paired)
                    .put("lastSeenEpochMs", d.lastSeenEpochMs))
            }
        }.toString()).commit()
    }

    private companion object {
        const val KEY_DEVICES = "devices_v1"
    }
}
