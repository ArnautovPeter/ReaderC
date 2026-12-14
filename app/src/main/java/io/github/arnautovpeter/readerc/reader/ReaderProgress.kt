package io.github.arnautovpeter.readerc.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.arnautovpeter.readerc.R
import org.json.JSONException
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

internal data class BookProgress(
    val page: Int,
    val pages: Int,
    val fraction: Float,
    val chapters: List<Float>,
)

internal fun bookProgress(
    positions: List<List<Locator>>,
    location: Locator?,
): BookProgress? {
    val count = positions.sumOf { it.size }
    if (count == 0) return null
    val fraction =
        location
            ?.locations
            ?.totalProgression
            ?.takeIf { it.isFinite() }
            ?.coerceIn(0.0, 1.0)
            ?.toFloat()
            ?: ((location?.locations?.position ?: 1) - 1).toFloat().div(count).coerceIn(0f, 1f)
    val page = (location?.locations?.position ?: (fraction * count).toInt().plus(1)).coerceIn(1, count)
    var preceding = 0
    val chapters =
        positions.mapNotNull { chapter ->
            val start = preceding.toFloat() / count
            preceding += chapter.size
            start.takeIf { chapter.isNotEmpty() }
        }
    return BookProgress(page, count, fraction, chapters)
}

@Composable
internal fun ReaderProgressFooter(
    progress: BookProgress,
    color: Color,
    showCounter: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (showCounter) {
            Text(
                stringResource(R.string.reader_page_count, progress.page, progress.pages),
                style = MaterialTheme.typography.titleMedium,
                color = color,
            )
        }
        Canvas(Modifier.fillMaxWidth().height(18.dp)) {
            val inset = 4.dp.toPx()
            val width = (size.width - 2 * inset).coerceAtLeast(0f)
            val y = size.height / 2
            drawLine(color.copy(alpha = 0.6f), Offset(inset, y), Offset(inset + width, y), 1f)
            progress.chapters.filter { it > 0f && it < 1f }.forEach { chapter ->
                val x = inset + chapter * width
                drawLine(color.copy(alpha = 0.6f), Offset(x, y - 4.dp.toPx()), Offset(x, y + 4.dp.toPx()), 1f)
            }
            for (x in listOf(inset, inset + width)) {
                drawLine(color.copy(alpha = 0.95f), Offset(x, y - 6.dp.toPx()), Offset(x, y + 6.dp.toPx()), 1.5f)
            }
            drawCircle(color.copy(alpha = 0.95f), 4.dp.toPx(), Offset(inset + progress.fraction * width, y))
        }
    }
}

/** The catalog receives a scalar summary, never Readium locators or JSON interpretation. */
internal fun storedReadingFraction(serialized: String?): Float? {
    if (serialized == null) return null
    return try {
        val value = JSONObject(serialized).optJSONObject("locations")?.opt("totalProgression") as? Number ?: return null
        value.toDouble().takeIf { it.isFinite() && it in 0.0..1.0 }?.toFloat()
    } catch (_: JSONException) {
        null
    }
}
