package com.example.tonight.feature.auth.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.tink.AeadSerializer
import java.io.File

fun createSessionDataStore(
    context: Context
): DataStore<StoredSession?> {

    val serializer = AeadSerializer(
        aead = SessionCrypto.createAead(),
        wrappedSerializer = StoredSessionSerializer,
        associatedData = "auth-session".encodeToByteArray()
    )

    return DataStoreFactory.create(
        serializer = serializer,
        corruptionHandler = ReplaceFileCorruptionHandler { null },
        produceFile = {
            File(context.noBackupFilesDir, "auth-session.enc")
        }
    )
}
