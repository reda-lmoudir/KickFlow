package com.reda.kickflow.data.auth

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

// The Keystore is not available in unit tests, so a reversible stand-in
// cipher is used; what is tested is the store's own behaviour.
private class XorCipher : SecretCipher {
    override fun encrypt(plain: ByteArray) = plain.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
    override fun decrypt(data: ByteArray) = encrypt(data)
}

private class BrokenCipher : SecretCipher {
    override fun encrypt(plain: ByteArray): ByteArray = plain
    override fun decrypt(data: ByteArray): ByteArray = throw IllegalStateException("wrong key")
}

class SessionStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val session = KickSession(
        token = "12345|abc",
        cookieHeader = "session_token=12345%7Cabc; cf_clearance=zzz",
        userAgent = "Mozilla/5.0 test",
        username = "reda",
        avatarUrl = null,
    )

    private fun file() = File(folder.root, "nested/kick_session.bin")

    @Test
    fun missingFileMeansSignedOut() {
        assertNull(SessionStore(file(), XorCipher()).load())
    }

    @Test
    fun savedSessionComesBack() {
        val store = SessionStore(file(), XorCipher())
        store.save(session)
        assertEquals(session, SessionStore(file(), XorCipher()).load())
    }

    @Test
    fun theTokenIsNotWrittenInThePlain() {
        SessionStore(file(), XorCipher()).save(session)
        val raw = file().readBytes().decodeToString()
        assertFalse(raw.contains("12345|abc"))
        assertFalse(raw.contains("cf_clearance"))
    }

    @Test
    fun clearRemovesTheSession() {
        val store = SessionStore(file(), XorCipher())
        store.save(session)
        assertNotNull(store.load())
        store.clear()
        assertNull(store.load())
        assertFalse(file().exists())
    }

    @Test
    fun anUnreadableFileMeansSignedOutInsteadOfACrash() {
        SessionStore(file(), XorCipher()).save(session)
        assertNull(SessionStore(file(), BrokenCipher()).load())

        file().writeBytes(byteArrayOf(1, 2, 3))
        assertNull(SessionStore(file(), XorCipher()).load())
        assertTrue(file().exists())
    }
}
