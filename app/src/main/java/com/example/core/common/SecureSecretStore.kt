package com.example.core.common

import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

/**
 * Abstraction for secure secret and API key storage backed by Android Keystore.
 *
 * Note (STEP 1 Foundation):
 * API keys are NEVER stored in plain DataStore. This abstraction prepares
 * hardware-backed Android Keystore key management for STEP 2 provider credentials.
 */
interface SecureSecretStore {
    fun isKeystoreReady(): Boolean
    fun hasSecret(alias: String): Boolean
    fun clearSecret(alias: String)
    fun clearAllSecrets() {}
}

class AndroidKeystoreSecretStore : SecureSecretStore {

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS = "capkidi_master_key_v1"
    }

    override fun isKeystoreReady(): Boolean {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (!keyStore.containsAlias(MASTER_KEY_ALIAS)) {
                generateMasterKey()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun hasSecret(alias: String): Boolean {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            keyStore.containsAlias(alias)
        } catch (_: Exception) {
            false
        }
    }

    override fun clearSecret(alias: String) {
        try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(alias)) {
                keyStore.deleteEntry(alias)
            }
        } catch (_: Exception) {
            // No-op in foundation stage
        }
    }

    override fun clearAllSecrets() {
        try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val aliases = keyStore.aliases().toList()
            aliases.forEach { alias ->
                if (alias.startsWith("capkidi_") || alias.startsWith("provider_") || alias.startsWith("slot_")) {
                    keyStore.deleteEntry(alias)
                }
            }
        } catch (_: Exception) {
            // Safe ignore
        }
    }

    private fun generateMasterKey(): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}
