package io.github.arnautovpeter.readerc.reader

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.readium.r2.shared.util.getOrElse
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class EpubOpenerTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun opensRealFixtureInSpineOrderAndServesSanitizedHtmlAndImage() =
        runBlocking {
            val file = temporary.newFile("book.epub")
            checkNotNull(javaClass.getResourceAsStream("/books/reading-sample.epub")).use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            val original = file.readBytes()
            val publication = openEpub(RuntimeEnvironment.getApplication(), file)
            try {
                assertEquals("湖边的一天", publication.metadata.title)
                assertEquals(listOf("第一章：出发", "第二章：湖边", "第三章：回家"), publication.tableOfContents.map { it.title })
                assertEquals(3, publication.readingOrder.size)
                val chapter = publication.get(publication.readingOrder[1])!!
                val html = chapter.read().getOrElse { error(it.message) }.toString(Charsets.UTF_8)
                assertTrue(html.contains("第二章：湖边"))
                assertTrue(html.contains("lake.png"))
                assertFalse(html.contains("PUBLICATION_SCRIPT_EXECUTED"))
                val image = publication.resources.first { it.href.toString().endsWith("lake.png") }
                val bytes = publication.get(image)!!.read().getOrElse { error(it.message) }
                assertTrue(bytes.take(8).toByteArray().contentEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)))
                assertTrue(original.contentEquals(file.readBytes()))
            } finally {
                publication.close()
            }
        }

    @Test(expected = IOException::class)
    fun rejectsInvalidBookWithoutCreatingAPublication(): Unit =
        runBlocking {
            val file = temporary.newFile("invalid.epub")
            file.writeText("This is not an EPUB archive")
            openEpub(RuntimeEnvironment.getApplication(), file).close()
        }

    @Test(expected = IOException::class)
    fun rejectsFixedLayoutEpubInsteadOfPassingItToTheReflowableReader(): Unit =
        runBlocking {
            val file = temporary.newFile("fixed.epub")
            ZipInputStream(checkNotNull(javaClass.getResourceAsStream("/books/reading-sample.epub"))).use { input ->
                ZipOutputStream(file.outputStream()).use { output ->
                    var entry = input.nextEntry
                    while (entry != null) {
                        var bytes = input.readBytes()
                        if (entry.name.endsWith("book.opf")) {
                            bytes =
                                bytes
                                    .toString(Charsets.UTF_8)
                                    .replace(
                                        "</metadata>",
                                        """<meta property="rendition:layout">pre-paginated</meta></metadata>""",
                                    ).toByteArray()
                        }
                        val copy = ZipEntry(entry.name)
                        copy.method = entry.method
                        if (copy.method == ZipEntry.STORED) {
                            copy.size = bytes.size.toLong()
                            copy.crc = CRC32().apply { update(bytes) }.value
                        }
                        output.putNextEntry(copy)
                        output.write(bytes)
                        output.closeEntry()
                        entry = input.nextEntry
                    }
                }
            }
            openEpub(RuntimeEnvironment.getApplication(), file).close()
        }
}
