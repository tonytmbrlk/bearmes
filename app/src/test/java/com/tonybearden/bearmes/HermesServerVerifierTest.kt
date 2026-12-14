package com.tonybearden.bearmes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HermesServerVerifierTest {
    @Test
    fun acceptsCurrentHermesHealthContract() {
        val result = HermesServerVerifier.parseHealthResponse(
            """{"ok":true,"version":"1.0.3","displayVersion":"1.0.3","commit":"abc","auth_required":true}"""
        )

        assertTrue(result.isHermes)
        assertEquals("1.0.3", result.version)
    }

    @Test
    fun rejectsGenericHealthyJson() {
        val result = HermesServerVerifier.parseHealthResponse("""{"ok":true,"service":"other"}""")

        assertFalse(result.isHermes)
    }

    @Test
    fun rejectsHermesShapeWhenNotHealthy() {
        val result = HermesServerVerifier.parseHealthResponse(
            """{"ok":false,"version":"1.0.3","auth_required":true}"""
        )

        assertFalse(result.isHermes)
    }
}
