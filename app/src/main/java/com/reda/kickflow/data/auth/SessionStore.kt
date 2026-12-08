package com.reda.kickflow.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.reda.kickflow.kick.kickJson
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

interface SecretCipher {
    fun encrypt(plain: ByteArray): ByteArray
    fun decrypt(data: ByteArray): ByteArray
}

// AES-256-GCM with a key that lives in the Android Keystore (never leaves the
// secure hardware / system process). The 12-byte IV is stored in front of the
// ciphertext. The key is created on first use, so merely reading a missing
// session file never touches the Keystore.
class KeystoreCipher : SecretCipher {

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    override fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return cipher.iv + cipher.doFinal(plain)
    }

    override fun decrypt(data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            key(),
            GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES),
        )
        return cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES)
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "kickflow_session_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}

// Keeps the signed-in session on disk, encrypted. The file lives in
// noBackupFilesDir, so it is never copied by Android's cloud backup or a
// device-to-device transfer (the Keystore key would not survive that anyway).
// Any read problem (missing file, wrong key, corruption) just means "signed out".
@Singleton
class SessionStore internal constructor(
    private val file: File,
    private val cipher: SecretCipher,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        File(context.noBackupFilesDir, FILE_NAME),
        KeystoreCipher(),
    )

    fun load(): KickSession? {
        if (!file.exists()) return null
        return runCatching {
            val json = cipher.decrypt(file.readBytes()).decodeToString()
            kickJson.decodeFromString(KickSession.serializer(), json)
        }.getOrNull()
    }

    fun save(session: KickSession) {
        val json = kickJson.encodeToString(KickSession.serializer(), session)
        file.parentFile?.mkdirs()
        file.writeBytes(cipher.encrypt(json.encodeToByteArray()))
    }

    fun clear() {
        runCatching { file.delete() }
    }

    private companion object {
        const val FILE_NAME = "kick_session.bin"
    }
}
