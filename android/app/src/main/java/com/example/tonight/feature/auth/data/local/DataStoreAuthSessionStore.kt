package com.example.tonight.feature.auth.data.local

import androidx.datastore.core.DataStore
import com.example.tonight.feature.auth.data.mapper.toSession
import com.example.tonight.feature.auth.data.mapper.toStoredSession
import com.example.tonight.feature.auth.domain.model.AuthSession
import com.example.tonight.feature.auth.domain.session.AuthSessionStore
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException
import java.time.format.DateTimeParseException
import javax.inject.Inject

class DataStoreAuthSessionStore @Inject constructor(
    private val dataStore: Lazy<DataStore<StoredSession?>>
) : AuthSessionStore {

    override suspend fun read(): AuthSession? = storageOperation {
        val session = dataStore.get().data.first()

        try {
            session?.toSession()
        } catch (e: IllegalArgumentException) {
            throw IOException("Invalid stored session", e)
        } catch (e: DateTimeParseException) {
            throw IOException("Invalid session date", e)
        }
    }

    override suspend fun write(session: AuthSession): Unit = storageOperation {
        dataStore.get().updateData {
            session.toStoredSession()
        }
    }

    override suspend fun clear(): Unit = storageOperation {
        dataStore.get().updateData { null }
    }

    private suspend fun <T> storageOperation(
        operation: suspend () -> T
    ): T = withContext(Dispatchers.IO) {
        try {
            operation()
        } catch (e: GeneralSecurityException) {
            throw IOException("Session key unavailable", e)
        } catch (e: ProviderException) {
            throw IOException("Session encryption unavailable", e)
        }
    }
}