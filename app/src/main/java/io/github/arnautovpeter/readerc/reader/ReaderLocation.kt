@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import org.json.JSONException
import org.json.JSONObject
import org.readium.navigator.web.reflowable.ReflowableWebGoLocation
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url

/** Stale or corrupt progress must never prevent a book from opening. */
internal fun decodeReadingLocation(
    serialized: String?,
    resources: Set<Url>,
): ReflowableWebGoLocation? {
    if (serialized == null) return null
    return try {
        val json = JSONObject(serialized)
        val locations = json.optJSONObject("locations")
        if (json.has("locations") && locations == null) return null
        if (locations?.has("progression") == true) {
            val raw = locations.opt("progression") as? Number ?: return null
            if (!raw.toDouble().isFinite() || raw.toDouble() !in 0.0..1.0) return null
        }
        val locator = Locator.fromJSON(json) ?: return null
        if (locator.href !in resources) return null
        val progression = locator.locations.progression
        if (progression != null && (!progression.isFinite() || progression !in 0.0..1.0)) return null
        ReflowableWebGoLocation(locator)
    } catch (_: JSONException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
