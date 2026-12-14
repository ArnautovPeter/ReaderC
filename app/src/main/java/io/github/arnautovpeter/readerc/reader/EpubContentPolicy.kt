package io.github.arnautovpeter.readerc.reader

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.ByteArrayInputStream

/** Applied to display resources before Readium injects its own trusted scripts. */
internal fun safePublicationHtml(bytes: ByteArray): ByteArray {
    val document = Jsoup.parse(ByteArrayInputStream(bytes), null, "")
    document.select("script, iframe, object, embed, form, base, meta[http-equiv]").remove()
    for (element in document.allElements) {
        for (attribute in element.attributes().asList()) {
            val name = attribute.key.lowercase()
            if (name.startsWith("on") || name == "srcdoc" ||
                (
                    name in setOf("href", "src", "action", "xlink:href") &&
                        attribute.value.trim().startsWith("javascript:", ignoreCase = true)
                )
            ) {
                element.removeAttr(attribute.key)
            }
        }
    }
    document
        .head()
        .prependElement("meta")
        .attr("http-equiv", "Content-Security-Policy")
        .attr(
            "content",
            // Readium's virtual hostnames contain underscores, invalid in CSP host sources.
            // Wildcard hosts with an exact trusted script path work; network access is denied separately.
            "default-src 'none'; " +
                "script-src https://*/readium/navigator/web/internals/generated/reflowable-injectable-script.js " +
                "https://*/reader/selection.js; " +
                "style-src 'unsafe-inline' 'self' https://*/readium/; " +
                "img-src 'self' data:; font-src 'self' https://*/readium/fonts/; " +
                "connect-src 'none'; frame-src 'none'; base-uri 'none'; form-action 'none'",
        )
    document
        .head()
        .appendElement("script")
        .attr("src", "https://readium_assets/reader/selection.js")
        .attr("defer", "defer")
    document.outputSettings().syntax(Document.OutputSettings.Syntax.xml).charset(Charsets.UTF_8)
    return document.outerHtml().toByteArray(Charsets.UTF_8)
}
