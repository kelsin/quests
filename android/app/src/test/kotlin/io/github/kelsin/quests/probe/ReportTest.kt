package io.github.kelsin.quests.probe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportTest {
    private val device = mapOf<String, Any>("model" to "RPD", "sdk" to 34)

    @Test
    fun reportShape() {
        val r = buildReport(
            1000L, device, "/storage/emulated/0/ES-DE", true, true, true, true, false,
            "game-start\t5\t/roms/a b.sfc\n",
            listOf(Marker(10L, "scenario 1")),
            listOf(UsageRecord(20L, 1, "ACTIVITY_RESUMED", "org.es_de.frontend", "Main"), UsageRecord(30L, 99, "99", "x", null)),
        )
        assertEquals(
            setOf(
                "generated_at", "device", "es_de_dir", "custom_event_scripts", "usage_access",
                "es_de_installed", "scripts_installed", "all_files_access", "activity_tsv", "markers", "usage_events",
            ),
            r.keys().asSequence().toSet(),
        )
        assertEquals(1000L, r.getLong("generated_at"))
        assertEquals("RPD", r.getJSONObject("device").getString("model"))
        assertTrue(r.getBoolean("custom_event_scripts"))
        assertTrue(r.getBoolean("scripts_installed"))
        assertFalse(r.getBoolean("all_files_access"))
        assertEquals("game-start\t5\t/roms/a b.sfc\n", r.getString("activity_tsv"))
        assertEquals("scenario 1", r.getJSONArray("markers").getJSONObject(0).getString("label"))
        val e = r.getJSONArray("usage_events")
        assertEquals(2, e.length())
        assertEquals("ACTIVITY_RESUMED", e.getJSONObject(0).getString("type_name"))
        assertEquals("org.es_de.frontend", e.getJSONObject(0).getString("pkg"))
        assertEquals("Main", e.getJSONObject(0).getString("cls"))
        assertTrue(e.getJSONObject(1).isNull("cls"))
    }

    @Test
    fun reportWithoutUsageAccess() {
        val r = buildReport(1L, device, "/x", null, false, false, false, false, null, emptyList(), emptyList())
        assertFalse(r.getBoolean("usage_access"))
        assertEquals(0, r.getJSONArray("usage_events").length())
        assertTrue(r.isNull("custom_event_scripts"))
        assertTrue(r.isNull("activity_tsv"))
        assertEquals(0, r.getJSONArray("markers").length())
    }
}
