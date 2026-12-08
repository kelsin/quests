package io.github.kelsin.quests.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceNameTest {
    @Test
    fun sanitize() {
        assertEquals("retroid-pocket-nova", sanitizeHostname("Retroid Pocket Nova"))
        assertEquals("ayn-odin-2-mini", sanitizeHostname("  AYN Odin_2 (Mini)! "))
        assertEquals("caf", sanitizeHostname("Café"))
        assertNull(sanitizeHostname("!!!"))
        assertEquals("a".repeat(63), sanitizeHostname("a".repeat(80)))
    }

    @Test
    fun deviceNamePrefersGlobalThenModel() {
        assertEquals("pocket-nova", deviceName(null, "Pocket Nova"))
        assertEquals("pocketnova", deviceName("POCKETNOVA", "x"))
        assertEquals("x", deviceName("!!!", "x"))
        assertEquals("android", deviceName("!!!", "!!!"))
    }
}
