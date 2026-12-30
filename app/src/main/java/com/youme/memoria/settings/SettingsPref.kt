package com.youme.memoria.settings


import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.youme.memoria.search.SearchLayout
import com.youme.memoria.search.toSearchStates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "general_settings")

object SettingsPrefs {
    val IndicatorStatus = booleanPreferencesKey("indicator_status")
    val SearchLayoutKey = stringPreferencesKey("search_layout")

    suspend fun setSearchLayout(context: Context, searchLayout: SearchLayout) {
        context.dataStore.edit { prefs ->
            prefs[SearchLayoutKey] = searchLayout.name
        }
    }
    fun searchLayout(context: Context): Flow<SearchLayout> =
        context.dataStore.data.map { prefs ->
            runCatching {
                SearchLayout.valueOf(prefs[SearchLayoutKey] ?: "")
            }.getOrDefault(SearchLayout.STAGGERED)
        }
    suspend fun setIndicatorStatus(context: Context, status: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[IndicatorStatus] = status
        }
    }

    fun getIndicatorStatus(context: Context): Flow<Boolean> {
        return context.dataStore.data.map { prefs ->
            prefs[IndicatorStatus] ?: false
        }
    }
}