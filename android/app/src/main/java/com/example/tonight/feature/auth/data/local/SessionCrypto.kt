package com.example.tonight.feature.auth.data.local

import com.google.crypto.tink.Aead
import com.google.crypto.tink.integration.android.AndroidKeystore

internal object SessionCrypto {

    private const val KEY_ALIAS = "tonight.datastore.session"

    @Synchronized
    fun createAead(): Aead {
        if (!AndroidKeystore.hasKey(KEY_ALIAS)) {
            AndroidKeystore.generateNewAes256GcmKey(KEY_ALIAS)
        }

        return AndroidKeystore.getAead(KEY_ALIAS)
    }
}
