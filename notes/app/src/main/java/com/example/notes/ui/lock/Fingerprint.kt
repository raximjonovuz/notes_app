package com.example.notes.ui.lock

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.annotation.RequiresApi
import com.example.notes.util.Logger
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Opens a locked note with the fingerprint instead of the PIN. Works through a
 * key that Android destroys when a new fingerprint is added to the phone: then
 * the PIN is needed once, so a stranger's finger added later opens nothing.
 *
 * Android 11 and newer; older ones cannot ask for a strong sensor alone.
 */
internal object Fingerprint {
    private fun keyName(userId: Int) = "note_fingerprint_$userId"

    fun isReady(context: Context, userId: Int): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasSensor(context) && cipher(userId) != null

    /** After the PIN was entered or made: from now on the fingerprints on the phone count. */
    fun trust(context: Context, userId: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !hasSensor(context) || cipher(userId) != null) return
        runCatching {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(
                    KeyGenParameterSpec.Builder(keyName(userId), KeyProperties.PURPOSE_ENCRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_CBC)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_PKCS7)
                        .setUserAuthenticationRequired(true)
                        .setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                        .setInvalidatedByBiometricEnrollment(true)
                        .build()
                )
                generateKey()
            }
        }.onFailure { Logger.w("Fingerprint", "no key", it) }
    }

    /** Someone who did not know the PIN made a new one: the old key must not stay valid for them or before them. */
    fun forget(userId: Int) {
        runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(keyName(userId)) }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    fun ask(context: Context, userId: Int, title: String, usePin: String, stop: CancellationSignal, onOpen: () -> Unit) {
        val cipher = cipher(userId) ?: return
        BiometricPrompt.Builder(context)
            .setTitle(title)
            .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG)
            .setNegativeButton(usePin, context.mainExecutor) { _, _ -> }
            .build()
            .authenticate(
                BiometricPrompt.CryptoObject(cipher),
                stop,
                context.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        // Fails unless the sensor itself has let the key be used.
                        val real = runCatching { result!!.cryptoObject!!.cipher!!.doFinal(ByteArray(1)) }.isSuccess
                        if (real) onOpen()
                    }
                }
            )
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun hasSensor(context: Context) =
        context.getSystemService(BiometricManager::class.java)
            ?.canAuthenticate(Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    /** Null when there is no key, or a new fingerprint has destroyed it. */
    private fun cipher(userId: Int): Cipher? = runCatching {
        val key = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.getKey(keyName(userId), null) as? SecretKey
            ?: return null
        Cipher.getInstance("AES/CBC/PKCS7Padding").apply { init(Cipher.ENCRYPT_MODE, key) }
    }.getOrNull()
}
