package io.github.arnautovpeter.readerc.reader

import android.app.Application
import android.graphics.Bitmap
import android.util.Size
import io.github.arnautovpeter.readerc.library.BookDescription
import org.readium.r2.shared.publication.Layout
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.coverFitting
import org.readium.r2.shared.publication.services.isProtected
import org.readium.r2.shared.util.Try
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.data.ReadError
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.http.HttpClient
import org.readium.r2.shared.util.http.HttpError
import org.readium.r2.shared.util.http.HttpRequest
import org.readium.r2.shared.util.http.HttpStreamResponse
import org.readium.r2.shared.util.http.HttpTry
import org.readium.r2.shared.util.resource.TransformingContainer
import org.readium.r2.shared.util.resource.map
import org.readium.r2.shared.util.toUrl
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

internal suspend fun inspectEpub(
    application: Application,
    file: File,
): BookDescription {
    val publication = openEpub(application, file)
    return try {
        BookDescription(
            publication.metadata.title?.takeIf { it.isNotBlank() } ?: "Untitled book",
            publication.metadata.authors
                .mapNotNull { it.name }
                .joinToString(", "),
        )
    } finally {
        publication.close()
    }
}

internal suspend fun openEpub(
    application: Application,
    file: File,
): Publication {
    // Validate archive metadata before any entry is decompressed. Nothing is extracted.
    ZipFile(file).use { archive ->
        var total = 0L
        var entries = 0
        for (entry in archive.entries()) {
            entries++
            if (entries > 10000 || entry.name.startsWith("/") || entry.name.contains('\\') ||
                entry.name.split('/').contains("..") || entry.size < 0 || entry.size > 32L * 1024 * 1024
            ) {
                throw IOException("Unsafe or oversized EPUB archive")
            }
            total += entry.size
            if (total > 256L * 1024 * 1024) throw IOException("EPUB archive is too large")
        }
    }
    val http =
        object : HttpClient {
            override suspend fun stream(request: HttpRequest): HttpTry<HttpStreamResponse> =
                Try.failure(HttpError.IO(IOException("Network resources are disabled")))
        }
    val retriever = AssetRetriever(application.contentResolver, http)
    val asset = retriever.retrieve(file.toUrl(isDirectory = false)).getOrElse { throw IOException("Cannot read book") }
    val opener = PublicationOpener(DefaultPublicationParser(application, http, retriever, pdfFactory = null))
    val publication =
        opener
            .open(asset, allowUserInteraction = false, onCreatePublication = {
                val htmlResources =
                    (manifest.readingOrder + manifest.resources)
                        .filter { it.mediaType?.isHtml == true }
                        .map { it.url() }
                        .toSet()
                container =
                    TransformingContainer(container) { url, resource ->
                        if (url !in htmlResources) {
                            resource
                        } else {
                            resource.map { bytes ->
                                if (bytes.size > 2 * 1024 * 1024) {
                                    Try.failure(ReadError.Decoding("Chapter exceeds prototype size limit"))
                                } else {
                                    Try.success(safePublicationHtml(bytes))
                                }
                            }
                        }
                    }
            })
            .getOrElse {
                asset.close()
                throw IOException("Invalid or unsupported EPUB")
            }
    if (!publication.conformsTo(Publication.Profile.EPUB) ||
        publication.metadata.layout == Layout.FIXED || publication.isProtected
    ) {
        publication.close()
        throw IOException("Only unprotected reflowable EPUBs are supported")
    }
    return publication
}

/** Bounded library thumbnail; original EPUB bytes are never modified. */
internal suspend fun epubCover(
    application: Application,
    file: File,
): ByteArray? {
    val publication = openEpub(application, file)
    return try {
        val bitmap = publication.coverFitting(Size(240, 360)) ?: return null
        ByteArrayOutputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            output.toByteArray()
        }
    } finally {
        publication.close()
    }
}
