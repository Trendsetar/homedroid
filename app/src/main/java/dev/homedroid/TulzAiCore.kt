package dev.homedroid

import java.net.URI
import java.util.Locale

/**
 * Pure model and validation rules for the @ Tulz Ai device layer.
 * Network calls and credential storage belong to the Android adapter, not this core.
 */
object TulzAiCore {
    const val ROLE_CENTRAL = "central"
    const val ROLE_INFERENCE = "inference"
    const val ROLE_TRADING = "trading"
    const val ROLE_COMMAND = "command"

    const val STATE_UNKNOWN = "unknown"
    const val STATE_ONLINE = "online"
    const val STATE_OFFLINE = "offline"
    const val STATE_NEEDS_PAIRING = "needs_pairing"

    data class Device(
        val id: String,
        val displayName: String,
        val role: String,
        val endpoint: String,
        val state: String = STATE_UNKNOWN,
        val paired: Boolean = false,
        val lastSeenEpochMs: Long = 0L,
    )

    data class TaskPolicy(
        val requiresApproval: Boolean,
        val mayExecuteAutomatically: Boolean,
    )

    /** Stable built-in role presets. Known private worker endpoints are prefilled; pairing remains explicit. */
    fun presets(): List<Device> = listOf(
        Device("realme-central", "Realme C25Y", ROLE_CENTRAL, "http://127.0.0.1:8787"),
        Device("oppo-inference", "OPPO F9", ROLE_INFERENCE, "http://100.64.86.0:8081"),
        Device("oneplus-trading", "OnePlus 7", ROLE_TRADING, "http://100.85.28.36:8091"),
        Device("iphone-command", "iPhone command centre", ROLE_COMMAND, ""),
    )

    fun normalizeRole(value: String): String? = value.trim().lowercase(Locale.ROOT)
        .takeIf { it in setOf(ROLE_CENTRAL, ROLE_INFERENCE, ROLE_TRADING, ROLE_COMMAND) }

    /**
     * Only HTTP(S) endpoints with a host and valid port are accepted. Cleartext HTTP is
     * allowed for private-network compatibility, but callers must enforce private routing
     * and authenticated transport before sending credentials or sensitive data.
     */
    fun normalizeEndpoint(value: String): String? {
        val raw = value.trim()
        if (raw.isEmpty() || raw.any { it.isWhitespace() }) return null
        return try {
            val uri = URI(raw).normalize()
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            if (scheme !in setOf("http", "https") || uri.host.isNullOrBlank()) return null
            if (uri.userInfo != null || uri.fragment != null) return null
            if (uri.port !in -1..65535 || uri.port == 0) return null
            val path = uri.rawPath.orEmpty().trimEnd('/')
            URI(scheme, null, uri.host.lowercase(Locale.ROOT), uri.port, path.ifEmpty { null }, uri.rawQuery, null).toASCIIString()
        } catch (_: Exception) {
            null
        }
    }

    /** Trading and sensitive device actions are never auto-executed by this policy. */
    fun policy(role: String, action: String): TaskPolicy {
        val normalizedRole = normalizeRole(role) ?: return TaskPolicy(true, false)
        val normalizedAction = action.trim().lowercase(Locale.ROOT)
        val trading = normalizedRole == ROLE_TRADING
        val sensitive = normalizedAction in setOf(
            "trade", "place_order", "close_order", "transfer", "delete", "shell", "install", "restart"
        )
        val approval = trading || sensitive
        return TaskPolicy(requiresApproval = approval, mayExecuteAutomatically = !approval)
    }

    fun canRoute(device: Device): Boolean =
        device.paired && device.state == STATE_ONLINE && normalizeEndpoint(device.endpoint) != null

    fun sanitizeState(value: String): String = value.trim().lowercase(Locale.ROOT)
        .takeIf { it in setOf(STATE_UNKNOWN, STATE_ONLINE, STATE_OFFLINE, STATE_NEEDS_PAIRING) }
        ?: STATE_UNKNOWN
}
