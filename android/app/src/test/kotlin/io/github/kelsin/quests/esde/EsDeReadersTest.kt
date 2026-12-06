package io.github.kelsin.quests.esde

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.xml.parsers.DocumentBuilderFactory

class EsDeReadersTest {
    private val settings = """<?xml version="1.0"?>
<string name="ROMDirectory" value="/sdcard/ROMs" />
<string name="MediaDirectory" value="" />
<string name="Theme" value="modern-DE" />
<bool name="CustomEventScripts" value="true" />
"""

    @Test
    fun settingsReadsDirectories() {
        val c = parseSettings(settings, "/storage/emulated/0/ES-DE")
        assertEquals("/storage/emulated/0/ROMs", c.romDirectory)
        assertNull(c.mediaDirectory)
        assertEquals("modern-DE", c.theme)
        assertTrue(c.customEventScripts)
    }

    @Test
    fun settingsExpandsTildeAndEsPath() {
        val c = parseSettings(
            """<string name="ROMDirectory" value="~/Roms" /><string name="MediaDirectory" value="%ESPATH%/media" />""",
            "/storage/emulated/0/ES-DE",
        )
        assertEquals("/storage/emulated/0/Roms", c.romDirectory)
        assertEquals("/storage/emulated/0/ES-DE/media", c.mediaDirectory)
        assertFalse(c.customEventScripts)
    }

    @Test
    fun malformedSettingsIsUnset() {
        val unset = EsDeConfig(null, null, false, null)
        assertEquals(unset, parseSettings("<string name=\"Theme\"", "/x"))
        assertEquals(unset, parseSettings(null, "/x"))
        assertEquals(unset, parseSettings("<!DOCTYPE a [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><a>&e;</a>", "/x"))
    }

    @Test
    fun gamelistReadsEntries() {
        val xml = """<?xml version="1.0"?>
<alternativeEmulator><label>X</label></alternativeEmulator>
<gameList>
  <game><path>./a.zip</path><name>A</name><hidden>true</hidden><nogamecount>true</nogamecount></game>
  <folder><path>./Dir</path><folderlink>Dir/x.m3u</folderlink></folder>
  <game><path>b.zip</path></game>
</gameList>"""
        assertEquals(
            listOf(
                GamelistEntry("a.zip", "A", hidden = true, noGameCount = true, folderLink = null),
                GamelistEntry("Dir", null, hidden = false, noGameCount = false, folderLink = "Dir/x.m3u"),
                GamelistEntry("b.zip", null, hidden = false, noGameCount = false, folderLink = null),
            ),
            parseGamelist(xml),
        )
    }

    @Test
    fun gamelistStripsDotSlash() {
        assertEquals("a/b.zip", parseGamelist("<gameList><game><path>./a/b.zip</path></game></gameList>")[0].path)
    }

    @Test
    fun malformedGamelistIsEmpty() {
        assertEquals(emptyList<GamelistEntry>(), parseGamelist("<gameList><game>"))
        assertEquals(emptyList<GamelistEntry>(), parseGamelist(null))
    }

    @Test
    fun customSystemsExpandRomPath() {
        val xml = """<?xml version="1.0"?>
<systemList>
  <system><name>foo</name><path>%ROMPATH%/foo/</path></system>
  <system><name>bar</name><path>/sdcard/Other</path></system>
</systemList>"""
        assertEquals(
            mapOf("foo" to "/storage/emulated/0/ROMs/foo", "bar" to "/storage/emulated/0/Other"),
            parseCustomSystems(xml, "/storage/emulated/0/ROMs"),
        )
        assertEquals(emptyMap<String, String>(), parseCustomSystems("<systemList>", "/r"))
    }

    @Test
    fun normalizesSdcardAliases() {
        assertEquals("/storage/emulated/0/ROMs", normalizePath("/sdcard/ROMs"))
        assertEquals("/storage/emulated/0", normalizePath("/sdcard"))
        assertEquals("/storage/emulated/0/a", normalizePath("/storage/self/primary//a/"))
        assertEquals("/sdcardx/a", normalizePath("/sdcardx/a"))
        assertEquals("/", normalizePath("/"))
    }

    @Test
    fun systemTableParses() {
        val json = """{"source":"s","systems":{"snes":{"name":"snes","fullname":"Super Nintendo","extensions":[".sfc",".zip"]}}}"""
        assertEquals(
            mapOf("snes" to SystemInfo("snes", "snes", "Super Nintendo", setOf(".sfc", ".zip"))),
            parseSystemTable(json),
        )
    }

    @Test
    fun doctypeIsRejectedBeforeParsing() {
        assertTrue(hasDtd("<!DOCTYPE a><a/>"))
        assertTrue(hasDtd("<!ENTITY e \"x\">"))
        assertFalse(hasDtd("<a/>"))
        assertNull(parseXmlFragment("<!DOCTYPE a><a/>"))
    }

    /** Android's DocumentBuilderFactory throws from setXIncludeAware (even with false), and may from the others. */
    private class StrictFactory(private val inner: DocumentBuilderFactory = DocumentBuilderFactory.newInstance()) :
        DocumentBuilderFactory() {
        override fun newDocumentBuilder() = inner.newDocumentBuilder()
        override fun setAttribute(name: String, value: Any) = inner.setAttribute(name, value)
        override fun getAttribute(name: String): Any = inner.getAttribute(name)
        override fun getFeature(name: String) = inner.getFeature(name)
        override fun setFeature(name: String, value: Boolean) = throw UnsupportedOperationException(name)
        override fun setXIncludeAware(state: Boolean) = throw UnsupportedOperationException()
        override fun setExpandEntityReferences(expandEntityRef: Boolean) = throw UnsupportedOperationException()
    }

    @Test
    fun parsesWhenTheFactoryRefusesHardening() {
        val c = parseSettings(settings, "/storage/emulated/0/ES-DE", StrictFactory())
        assertEquals("/storage/emulated/0/ROMs", c.romDirectory)
        assertTrue(c.customEventScripts)
        val games = parseGamelist("<gameList><game><path>./a.zip</path></game></gameList>", StrictFactory())
        assertEquals(listOf("a.zip"), games.map { it.path })
        assertEquals("a", parseXmlFragment("<a/>", StrictFactory())?.firstChild?.nodeName)
    }
}
