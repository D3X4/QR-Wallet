package io.github.d3x4.qrwallet.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.walletDataStore: DataStore<Preferences> by preferencesDataStore(name = "qr_wallet")

class WalletRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val stateKey = stringPreferencesKey("wallet_state_v1")

    val stateFlow: Flow<WalletState> = context.walletDataStore.data.map { prefs ->
        decode(prefs[stateKey])
    }

    suspend fun getState(): WalletState = decode(context.walletDataStore.data.first()[stateKey])

    suspend fun updateState(transform: (WalletState) -> WalletState): WalletState {
        var result = WalletState()
        context.walletDataStore.edit { prefs ->
            val current = decode(prefs[stateKey])
            result = transform(current)
            prefs[stateKey] = json.encodeToString(WalletState.serializer(), result)
        }
        return result
    }

    fun encodeBackup(state: WalletState): String =
        json.encodeToString(WalletState.serializer(), state)

    fun decodeBackup(raw: String): Result<WalletState> = runCatching {
        require(raw.isNotBlank()) { "Backup file is empty" }
        val migrated = raw
            .replace("\"type\":\"WHATSAPP\"", "\"type\":\"SOCIAL\"")
            .replace("\"type\":\"INSTAGRAM\"", "\"type\":\"SOCIAL\"")
            .replace("\"trashRetention\":\"FOREVER\"", "\"trashRetention\":\"YEAR_1\"")
        json.decodeFromString(WalletState.serializer(), migrated)
    }

    private fun decode(raw: String?): WalletState {
        if (raw.isNullOrBlank()) return WalletState()
        // Migrate legacy top-level social types and removed FOREVER retention into current enums
        val migrated = raw
            .replace("\"type\":\"WHATSAPP\"", "\"type\":\"SOCIAL\"")
            .replace("\"type\":\"INSTAGRAM\"", "\"type\":\"SOCIAL\"")
            .replace("\"trashRetention\":\"FOREVER\"", "\"trashRetention\":\"YEAR_1\"")
        return runCatching { json.decodeFromString(WalletState.serializer(), migrated) }
            .getOrDefault(WalletState())
    }
}
