package io.github.arnautovpeter.readerc.reader

import android.app.Application
import org.readium.r2.shared.publication.Layout
import org.readium.r2.shared.publication.Publication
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
import java.io.File
import java.io.IOException

internal suspend fun openEpub(
    application: Application,
    file: File,
): Publication {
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
