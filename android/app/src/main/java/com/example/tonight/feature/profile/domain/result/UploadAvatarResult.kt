package com.example.tonight.feature.profile.domain.result

sealed interface UploadAvatarResult {
    data object Success : UploadAvatarResult

    data class Failure(val reason: Error) : UploadAvatarResult

    enum class Error {
        UnreadableFile,
        InvalidFile,
        TooLarge,
        UnsupportedFormat,
        Unauthorized,
        Connection,
        Server,
        InvalidResponse,
    }
}
