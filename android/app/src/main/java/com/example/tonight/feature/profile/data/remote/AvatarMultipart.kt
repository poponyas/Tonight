package com.example.tonight.feature.profile.data.remote

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.IOException

private const val MAX_AVATAR_BYTES = 5 * 1024 * 1024

internal class AvatarTooLargeException : IllegalArgumentException("Avatar must be at most 5 MiB")

internal suspend fun createAvatarPart(
    resolver: ContentResolver,
    uri: Uri,
): MultipartBody.Part = withContext(Dispatchers.IO) {
    val input = resolver.openInputStream(uri)
        ?: throw IOException("Could not open selected image")

    val bytes = input.use { stream ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)

        while (output.size() <= MAX_AVATAR_BYTES) {
            val remaining = MAX_AVATAR_BYTES + 1 - output.size()
            val count = stream.read(buffer, 0, minOf(buffer.size, remaining))
            if (count == -1) break

            output.write(buffer, 0, count)
        }

        if (output.size() > MAX_AVATAR_BYTES) throw AvatarTooLargeException()
        require(output.size() > 0) { "Avatar must not be empty" }
        output.toByteArray()
    }

    val contentType = resolver.getType(uri)?.toMediaTypeOrNull()
    val body = bytes.toRequestBody(contentType)

    MultipartBody.Part.createFormData("file", "avatar", body)
}