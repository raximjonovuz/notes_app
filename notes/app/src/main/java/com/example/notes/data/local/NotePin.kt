package com.example.notes.data.local

import android.app.KeyguardManager
import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import com.example.notes.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * The PIN of the locked notes: one per account, only on this phone, never sent
 * anywhere. Kept as a hash that also needs a key which cannot leave the phone,
 * so the file alone is not enough to guess the PIN.
 *
 * A forgotten PIN is replaced, never a reason to delete notes.
 */
object NotePin {
    const val MIN_LENGTH = 6
    const val MAX_LENGTH = 12

    /** Wait before a new PIN on a phone that has no screen lock of its own. */
    const val RESET_WAIT_MS = 24 * 60 * 60 * 1000L

    private const val FREE_TRIES = 5
    private val WAITS_MS = longArrayOf(30_000, 60_000, 300_000, 900_000, 3_600_000)
    private const val ROUNDS = 100_000
    private const val KEY = "note_pin"

    enum class Check { OK, WRONG, WAIT, BROKEN }

    private val _changes = MutableStateFlow(0)

    /** Grows when anything here changes, for screens that show it. */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    private val mutex = Mutex()

    // Replaced in tests, which have neither a clock to wait for nor a key store.
    internal var clock: () -> Long = SystemClock::elapsedRealtime
    internal var bootCount: (Context) -> Int = {
        Settings.Global.getInt(it.contentResolver, Settings.Global.BOOT_COUNT, 0)
    }
    internal var key: (create: Boolean) -> SecretKey? = ::phoneKey

    private fun prefs(context: Context) = context.getSharedPreferences("note_pin", Context.MODE_PRIVATE)

    fun isSet(context: Context, userId: Int): Boolean = prefs(context).contains("hash_$userId")

    suspend fun set(context: Context, userId: Int, pin: String, afterReset: Boolean = false) {
        withContext(Dispatchers.Default) {
            mutex.withLock {
                val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                // A phone with a broken key store still gets a lock, with the hash alone.
                val signed = runCatching { hash(pin, salt, key(true)!!) }
                    .onFailure { Logger.w("NotePin", "no key store", it) }.getOrNull()
                change(context) {
                    putString("salt_$userId", encode(salt))
                    putString("hash_$userId", encode(signed ?: hash(pin, salt, null)))
                    putBoolean("signed_$userId", signed != null)
                    putBoolean("phoneLock_$userId", hasScreenLock(context))
                    remove("fails_$userId")
                    removeTimer("wait_$userId")
                    removeTimer("reset_$userId")
                    if (afterReset) {
                        putLong("resetAt_$userId", System.currentTimeMillis())
                        putBoolean("resetSeen_$userId", false)
                    }
                }
            }
        }
    }

    suspend fun check(context: Context, userId: Int, pin: String): Check = withContext(Dispatchers.Default) {
        mutex.withLock {
            val p = prefs(context)
            if (waitMs(context, userId) > 0) return@withLock Check.WAIT
            val salt = p.getString("salt_$userId", null)?.let(::decode)
            val stored = p.getString("hash_$userId", null)?.let(::decode)
            if (salt == null || stored == null) return@withLock Check.BROKEN
            val secret = if (p.getBoolean("signed_$userId", false)) {
                runCatching { key(false) }.getOrNull() ?: return@withLock Check.BROKEN
            } else null

            // Counted before the answer is known: closing the app in between does not save a try.
            val fails = p.getInt("fails_$userId", 0) + 1
            change(context) {
                putInt("fails_$userId", fails)
                if (fails >= FREE_TRIES) {
                    putTimer(context, "wait_$userId", WAITS_MS[(fails - FREE_TRIES).coerceAtMost(WAITS_MS.lastIndex)])
                }
            }
            val given = runCatching { hash(pin, salt, secret) }.getOrNull() ?: return@withLock Check.BROKEN
            if (!MessageDigest.isEqual(stored, given)) return@withLock Check.WRONG
            opened(context, userId)
            Check.OK
        }
    }

    /** The owner was here, with the PIN or the fingerprint: a running reset is not theirs. */
    fun opened(context: Context, userId: Int) = change(context) {
        remove("fails_$userId")
        removeTimer("wait_$userId")
        removeTimer("reset_$userId")
        putBoolean("phoneLock_$userId", hasScreenLock(context))
    }

    /** How long no further PIN is accepted, after too many wrong ones. */
    fun waitMs(context: Context, userId: Int): Long = timerLeft(context, "wait_$userId") ?: 0L

    /**
     * Whether the phone's own code may stand in for the PIN. Not when it was set
     * only after the notes were locked: anyone holding an open phone can set one.
     */
    fun phoneCodeCounts(context: Context, userId: Int): Boolean =
        hasScreenLock(context) && prefs(context).getBoolean("phoneLock_$userId", true)

    fun hasScreenLock(context: Context): Boolean =
        (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure

    /** Null: no reset is running. 0: the wait is over. */
    fun resetLeftMs(context: Context, userId: Int): Long? = timerLeft(context, "reset_$userId")

    fun startReset(context: Context, userId: Int) = change(context) {
        putTimer(context, "reset_$userId", RESET_WAIT_MS)
        // A screen lock set from now on does not shorten the wait.
        putBoolean("phoneLock_$userId", false)
    }

    /** When the PIN was last replaced without knowing it. */
    fun resetAt(context: Context, userId: Int): Long? =
        prefs(context).getLong("resetAt_$userId", 0L).takeIf { it > 0 }

    fun hasUnseenReset(context: Context, userId: Int): Boolean =
        !prefs(context).getBoolean("resetSeen_$userId", true)

    fun markResetSeen(context: Context, userId: Int) = change(context) { putBoolean("resetSeen_$userId", true) }

    fun clear(context: Context, userId: Int) = change(context) { ofUser(context, userId).forEach { remove(it) } }

    /** The guest signed in and their locked notes go along. */
    fun moveGuestTo(context: Context, userId: Int) {
        val all = prefs(context).all
        change(context) {
            ofUser(context, 0).forEach { name ->
                val to = name.removeSuffix("_0") + "_$userId"
                when (val value = all[name]) {
                    is String -> putString(to, value)
                    is Boolean -> putBoolean(to, value)
                    is Int -> putInt(to, value)
                    is Long -> putLong(to, value)
                }
                remove(name)
            }
        }
    }

    private fun ofUser(context: Context, userId: Int) = prefs(context).all.keys.filter { it.endsWith("_$userId") }

    private fun change(context: Context, edit: SharedPreferences.Editor.() -> Unit) {
        prefs(context).edit(commit = true) { edit() }
        _changes.value++
    }

    // Timers run on the time since the phone was started, which cannot be set by
    // hand. After a restart that time begins at zero, so only it is subtracted.

    private fun SharedPreferences.Editor.putTimer(context: Context, name: String, ms: Long) {
        putLong("left:$name", ms)
        putLong("from:$name", clock())
        putInt("boot:$name", bootCount(context))
    }

    private fun SharedPreferences.Editor.removeTimer(name: String) {
        remove("left:$name")
        remove("from:$name")
        remove("boot:$name")
    }

    private fun timerLeft(context: Context, name: String): Long? {
        val p = prefs(context)
        if (!p.contains("left:$name")) return null
        val from = if (p.getInt("boot:$name", 0) == bootCount(context)) p.getLong("from:$name", 0L) else 0L
        val gone = (clock() - from).coerceAtLeast(0L)
        val left = (p.getLong("left:$name", 0L) - gone).coerceAtLeast(0L)
        // Written down now and then, so that a restart does not lose what has passed.
        if (gone > 60_000 || from == 0L) p.edit(commit = true) { putTimer(context, name, left) }
        return left
    }

    private fun hash(pin: String, salt: ByteArray, secret: SecretKey?): ByteArray {
        // SHA1 inside PBKDF2 is what Android 7 has; the strength is in the key.
        val slow = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, ROUNDS, 256)).encoded
        return if (secret == null) slow else Mac.getInstance("HmacSHA256").run { init(secret); doFinal(slow) }
    }

    private fun phoneKey(create: Boolean): SecretKey? {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY, null) as? SecretKey)?.let { return it }
        if (!create) return null
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_SIGN).build())
            generateKey()
        }
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)
}
