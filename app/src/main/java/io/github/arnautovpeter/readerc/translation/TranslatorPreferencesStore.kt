package io.github.arnautovpeter.readerc.translation

import android.content.ComponentName
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.translatorPreferences by preferencesDataStore(name = "translator_preferences")

internal class TranslatorPreferencesStore(
    private val store: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.translatorPreferences)

    val preferred = store.data.map { values -> values[target]?.let(ComponentName::unflattenFromString) }

    suspend fun choose(component: ComponentName) {
        store.edit { it[target] = component.flattenToString() }
    }

    private companion object {
        val target = stringPreferencesKey("preferred_activity")
    }
}
