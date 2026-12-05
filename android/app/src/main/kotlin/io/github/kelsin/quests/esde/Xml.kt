package io.github.kelsin.quests.esde

import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource

private val DTD = Regex("<!(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE)
private val DECLARATION = Regex("""^\s*<\?xml[^>]*\?>""")

/** ES-DE files never contain a DTD; rejecting one up front keeps XXE protection independent of the parser. */
internal fun hasDtd(xml: String): Boolean = DTD.containsMatchIn(xml)

/** Best-effort hardening: Android's parser throws for some settings (e.g. setXIncludeAware, even with false). */
private inline fun tryHarden(setting: () -> Unit) {
    try {
        setting()
    } catch (_: Exception) {
    }
}

/**
 * Parses ES-DE XML that may have several top-level elements (es_settings.xml has none, gamelist.xml may start
 * with a sibling) by wrapping it in a synthetic root. Returns null when absent or malformed.
 */
internal fun parseXmlFragment(xml: String?): Element? = parseXmlFragment(xml, DocumentBuilderFactory.newInstance())

internal fun parseXmlFragment(xml: String?, factory: DocumentBuilderFactory): Element? {
    if (xml == null || hasDtd(xml)) return null
    return try {
        tryHarden { factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        tryHarden { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        tryHarden { factory.isExpandEntityReferences = false }
        val body = DECLARATION.replace(xml, "")
        factory.newDocumentBuilder().parse(InputSource(StringReader("<root>$body</root>"))).documentElement
    } catch (_: Exception) {
        null
    }
}

internal fun Element.children(vararg tags: String): List<Element> {
    val out = mutableListOf<Element>()
    val nodes = childNodes
    for (i in 0 until nodes.length) {
        val n = nodes.item(i)
        if (n is Element && n.tagName in tags) out.add(n)
    }
    return out
}

internal fun Element.childText(tag: String): String? = children(tag).firstOrNull()?.textContent?.trim()
