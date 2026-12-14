package io.github.arnautovpeter.readerc.reader

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubContentPolicyTest {
    @Test
    fun removesPublicationCodeButPreservesTextFormattingAndLocalImages() {
        val source = """<html><head><script>alert(1)</script></head><body onload="bad()">
            <h1>第一章</h1><p>“你好！”<em>中文 English 𠮷</em></p>
            <img src="lake.png" onerror="bad()"><a href="javascript:bad()">继续</a>
            <iframe src="https://example.com"></iframe></body></html>"""
        val result = Jsoup.parse(safePublicationHtml(source.toByteArray()).toString(Charsets.UTF_8))
        assertTrue(result.select("iframe, [onload], [onerror]").isEmpty())
        assertEquals(2, result.select("script").size)
        assertEquals(
            listOf("reader/pinyin.js", "reader/selection.js").map {
                "https://readium_assets/$it"
            },
            result.select("script").map { it.attr("src") },
        )
        assertTrue(result.select("script").all { it.data().isEmpty() })
        assertEquals("中文 English 𠮷", result.selectFirst("em")!!.text())
        assertEquals("lake.png", result.selectFirst("img")!!.attr("src"))
        assertFalse(result.selectFirst("a")!!.hasAttr("href"))
        val policy = result.selectFirst("meta[http-equiv=Content-Security-Policy]")!!.attr("content")
        assertTrue(policy.contains("https://*/reader/selection.js"))
        assertFalse(policy.contains("readium_assets"))
        assertFalse(policy.contains("readium_package"))
        assertTrue(policy.contains("connect-src 'none'"))
    }

    @Test
    fun replacesPublisherPolicyRatherThanAccumulatingConflictingPolicies() {
        val source = """<meta http-equiv="Content-Security-Policy" content="script-src * 'unsafe-inline'"><p>测试</p>"""
        val once = safePublicationHtml(source.toByteArray())
        val twice = safePublicationHtml(once)
        val result = Jsoup.parse(twice.toString(Charsets.UTF_8))
        assertEquals(2, result.select("script").size)
        assertEquals(1, result.select("meta[http-equiv=Content-Security-Policy]").size)
        assertTrue(result.text().contains("测试"))
    }
}
