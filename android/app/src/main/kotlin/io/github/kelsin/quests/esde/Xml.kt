package io.github.kelsin.quests.esde

import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource

private val DECLARATION = Regex("""^\s*<\?xml[^>]*\?>""")

/**
 * Parses ES-DE XML that may have several top-level elements (es_settings.xml has none, gamelist.xml may start
 * with a sibling) by wrapping it in a synthetic root. Returns null when absent or malformed.
 */
internal fun parseXmlFragment(xml: String?): Element? {
    if (xml == null) return null
    return try {
        val factory = DocumentBuilderFactory.newInstance()
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        factory.isXIncludeAware = false
        factory.isExpandEntityReferences = false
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
