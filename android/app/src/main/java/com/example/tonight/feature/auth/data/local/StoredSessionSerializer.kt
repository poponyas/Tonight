package com.example.tonight.feature.auth.data.local

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

object StoredSessionSerializer : Serializer<StoredSession?> {

    override val defaultValue: StoredSession? = null

    override suspend fun readFrom(input: InputStream): StoredSession? {
        try {
            return Json.decodeFromString<StoredSession?>(
                input.readBytes().decodeToString()
            )
        } catch (e: SerializationException) {
            throw CorruptionException("Invalid stored session", e)
        }
    }

    override suspend fun writeTo(
        t: StoredSession?,
        output: OutputStream
    ) {
        output.write(
            Json.encodeToString(t).encodeToByteArray()
        )
    }
}
