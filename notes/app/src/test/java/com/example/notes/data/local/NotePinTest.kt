package com.example.notes.data.local

import android.app.KeyguardManager
import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.notes.data.local.NotePin.Check
import com.example.notes.ui.lock.emailOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class NotePinTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var now = 1_000_000L
    private var boot = 1
    private var secret: SecretKey? = SecretKeySpec(ByteArray(32) { 7 }, "HmacSHA256")

    @Before
    fun setUp() {
        NotePin.clock = { now }
        NotePin.bootCount = { boot }
        NotePin.key = { secret }
        screenLock(true)
    }

    @After
    fun tearDown() = listOf(0, 5).forEach { NotePin.clear(context, it) }

    private fun screenLock(on: Boolean) =
        shadowOf(context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).setIsDeviceSecure(on)

    private fun check(pin: String, user: Int = 0) = runBlocking { NotePin.check(context, user, pin) }
    private fun set(pin: String, user: Int = 0, afterReset: Boolean = false) =
        runBlocking { NotePin.set(context, user, pin, afterReset) }

    @Test
    fun `only the right PIN opens, each account has its own, and it is not stored`() {
        set("123456"); set("999999", user = 5)
        assertEquals(listOf(Check.OK, Check.WRONG, Check.OK), listOf(check("123456"), check("123456", 5), check("999999", 5)))
        val stored = context.getSharedPreferences("note_pin", Context.MODE_PRIVATE).all.values.joinToString()
        assertFalse(stored.contains("123456"))
    }

    @Test
    fun `the file alone does not open anything on another phone`() {
        set("123456")
        secret = SecretKeySpec(ByteArray(32) { 8 }, "HmacSHA256")
        assertEquals(Check.WRONG, check("123456"))
        secret = null
        assertEquals(Check.BROKEN, check("123456"))
    }

    @Test
    fun `a phone without a key store still gets a lock`() {
        secret = null
        set("123456")
        assertEquals(listOf(Check.WRONG, Check.OK), listOf(check("000000"), check("123456")))
    }

    @Test
    fun `wrong tries wait longer and longer, also after a restart`() {
        set("123456")
        repeat(5) { assertEquals(Check.WRONG, check("000000")) }
        assertEquals("the right one has to wait too", Check.WAIT, check("123456"))
        assertEquals(30_000L, NotePin.waitMs(context, 0))
        now += 30_000
        assertEquals(Check.WRONG, check("000000"))
        assertEquals(60_000L, NotePin.waitMs(context, 0))

        // The time since the start begins again at zero.
        boot = 2; now = 20_000
        assertEquals(40_000L, NotePin.waitMs(context, 0))
        now = 60_000
        assertEquals(Check.OK, check("123456"))
        assertEquals("counted from the beginning again", Check.WRONG, check("000000"))
        assertEquals(0L, NotePin.waitMs(context, 0))
    }

    @Test
    fun `a reset takes a day and the old PIN stops it`() {
        set("123456")
        assertNull(NotePin.resetLeftMs(context, 0))
        NotePin.startReset(context, 0)
        now += NotePin.RESET_WAIT_MS / 2
        assertEquals(NotePin.RESET_WAIT_MS / 2, NotePin.resetLeftMs(context, 0))
        assertEquals("a wrong one does not", Check.WRONG, check("000000"))
        assertEquals(NotePin.RESET_WAIT_MS / 2, NotePin.resetLeftMs(context, 0))
        boot = 2; now = 0
        assertEquals("what has passed counts after a restart", NotePin.RESET_WAIT_MS / 2, NotePin.resetLeftMs(context, 0))
        now = NotePin.RESET_WAIT_MS
        assertEquals(0L, NotePin.resetLeftMs(context, 0))
        check("123456")
        assertNull(NotePin.resetLeftMs(context, 0))
    }

    @Test
    fun `the owner is told about a reset until they have seen it`() {
        set("123456")
        assertFalse(NotePin.hasUnseenReset(context, 0))
        set("654321", afterReset = true)
        assertEquals(Check.OK, check("654321"))
        assertTrue(NotePin.hasUnseenReset(context, 0))
        NotePin.markResetSeen(context, 0)
        assertFalse(NotePin.hasUnseenReset(context, 0))
        assertTrue(NotePin.resetAt(context, 0) != null)
    }

    @Test
    fun `a screen lock added after the PIN does not stand in for it`() {
        screenLock(false)
        set("123456")
        assertFalse(NotePin.phoneCodeCounts(context, 0))
        screenLock(true)
        assertFalse("anyone could have set it", NotePin.phoneCodeCounts(context, 0))
        check("123456")
        assertTrue("the owner has been here since", NotePin.phoneCodeCounts(context, 0))

        // No PIN on this phone yet, and the wait has begun.
        screenLock(false)
        NotePin.startReset(context, 5)
        screenLock(true)
        assertFalse(NotePin.phoneCodeCounts(context, 5))
    }

    @Test
    fun `the address is read only from a verified Google token`() {
        fun token(claims: String) = "h." + Base64.encodeToString(claims.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING) + ".s"
        assertEquals("a@example.com", emailOf(token("""{"email":"a@example.com","email_verified":true}""")))
        assertNull(emailOf(token("""{"email":"a@example.com","email_verified":false}""")))
        assertNull(emailOf("junk"))
    }
}
