package io.github.arnautovpeter.readerc.translation

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun translationIntent(
    text: String,
    component: ComponentName? = null,
) = Intent(Intent.ACTION_PROCESS_TEXT).apply {
    type = "text/plain"
    this.component = component
    putExtra(Intent.EXTRA_PROCESS_TEXT, text)
    putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
}

internal data class TranslatorTarget(
    val component: ComponentName,
    val label: String,
)

/** Android app handoff stays outside reader UI and never uses translation HTTP endpoints. */
internal class SelectedTextActions(
    private val context: Context,
) {
    fun copy(text: String) {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("", text))
    }

    suspend fun targets(): List<TranslatorTarget> =
        withContext(Dispatchers.IO) {
            context.packageManager
                .queryIntentActivities(translationIntent(""), PackageManager.MATCH_DEFAULT_ONLY)
                .filter { it.activityInfo.exported && it.activityInfo.enabled }
                .map {
                    TranslatorTarget(
                        ComponentName(it.activityInfo.packageName, it.activityInfo.name),
                        it.loadLabel(context.packageManager).toString(),
                    )
                }.distinctBy { it.component }
                .sortedBy { it.label.lowercase() }
        }

    fun translate(
        text: String,
        target: TranslatorTarget,
    ): Boolean =
        try {
            context.startActivity(translationIntent(text, target.component))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
}
