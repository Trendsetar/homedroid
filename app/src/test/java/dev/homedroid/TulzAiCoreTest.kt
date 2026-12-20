package dev.homedroid

import org.junit.Assert.*
import org.junit.Test

class TulzAiCoreTest {
    @Test fun presetsUseKnownPrivateWorkerEndpoints() {
        val devices = TulzAiCore.presets()
        assertEquals(4, devices.size)
        assertEquals(listOf("realme-central", "oppo-inference", "oneplus-trading", "iphone-command"), devices.map { it.id })
        assertEquals(listOf("http://127.0.0.1:8787", "http://100.64.86.0:8081", "http://100.85.28.36:8091", ""), devices.map { it.endpoint })\n        assertTrue(devices.all { !it.paired })
    }

    @Test fun endpointValidationRejectsUnsafeOrMalformedValues() {
        assertEquals("http://100.64.86.0:8081", TulzAiCore.normalizeEndpoint("HTTP://100.64.86.0:8081/"))
        assertEquals("https://worker.example:9443/api", TulzAiCore.normalizeEndpoint("https://worker.example:9443/api/"))
        listOf("", "worker.local:8081", "ftp://host", "https://user:pass@host", "https://host/#fragment", "https://host:0").forEach {
            assertNull(it, TulzAiCore.normalizeEndpoint(it))
        }
    }

    @Test fun onlyKnownRolesAreAccepted() {
        assertEquals(TulzAiCore.ROLE_INFERENCE, TulzAiCore.normalizeRole(" Inference "))
        assertNull(TulzAiCore.normalizeRole("admin"))
    }

    @Test fun routingRequiresPairingOnlineAndValidEndpoint() {
        val ready = TulzAiCore.Device("oppo", "OPPO F9", TulzAiCore.ROLE_INFERENCE, "http://100.64.86.0:8081", TulzAiCore.STATE_ONLINE, true)
        assertTrue(TulzAiCore.canRoute(ready))
        assertFalse(TulzAiCore.canRoute(ready.copy(paired = false)))
        assertFalse(TulzAiCore.canRoute(ready.copy(state = TulzAiCore.STATE_OFFLINE)))
        assertFalse(TulzAiCore.canRoute(ready.copy(endpoint = "bad")))
    }

    @Test fun tradingAndSensitiveActionsAlwaysRequireApproval() {
        val trade = TulzAiCore.policy(TulzAiCore.ROLE_TRADING, "chat")
        assertTrue(trade.requiresApproval)
        assertFalse(trade.mayExecuteAutomatically)
        val delete = TulzAiCore.policy(TulzAiCore.ROLE_CENTRAL, "delete")
        assertTrue(delete.requiresApproval)
        assertFalse(delete.mayExecuteAutomatically)
        val normal = TulzAiCore.policy(TulzAiCore.ROLE_INFERENCE, "chat")
        assertFalse(normal.requiresApproval)
        assertTrue(normal.mayExecuteAutomatically)
    }

    @Test fun unknownStatesFallBackToUnknown() {
        assertEquals(TulzAiCore.STATE_ONLINE, TulzAiCore.sanitizeState("ONLINE"))
        assertEquals(TulzAiCore.STATE_UNKNOWN, TulzAiCore.sanitizeState("compromised"))
    }
}
