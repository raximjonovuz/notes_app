package com.example.notes.ui.lock

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.example.notes.ui.auth.WEB_CLIENT_ID
import com.example.notes.util.Logger
import com.google.android.gms.auth.api.identity.BeginSignInRequest
import com.google.android.gms.auth.api.identity.Identity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The address in a Google ID token, or null when Google has not verified it. */
internal fun emailOf(idToken: String): String? = runCatching {
    val claims = Json.parseToJsonElement(
        String(Base64.decode(idToken.split('.')[1], Base64.URL_SAFE or Base64.NO_WRAP))
    ).jsonObject
    claims.getValue("email").jsonPrimitive.content.takeIf { claims["email_verified"]?.jsonPrimitive?.booleanOrNull == true }
}.getOrNull()

/**
 * Lets the user choose their Google account, only to see that it is theirs:
 * nobody is signed in or out. The result is its address, null when it failed.
 * Closing Google's window gives no result.
 */
@Composable
internal fun rememberGoogleEmail(onResult: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val result by rememberUpdatedState(onResult)
    val client = Identity.getSignInClient(context)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            val token = runCatching { client.getSignInCredentialFromIntent(it.data).googleIdToken }.getOrNull()
            result(token?.let(::emailOf))
        }
    }
    return {
        client.beginSignIn(
            BeginSignInRequest.builder()
                .setGoogleIdTokenRequestOptions(
                    BeginSignInRequest.GoogleIdTokenRequestOptions.builder()
                        .setSupported(true)
                        .setServerClientId(WEB_CLIENT_ID)
                        .setFilterByAuthorizedAccounts(false)
                        .build()
                )
                .setAutoSelectEnabled(false)
                .build()
        )
            .addOnSuccessListener { launcher.launch(IntentSenderRequest.Builder(it.pendingIntent.intentSender).build()) }
            .addOnFailureListener {
                Logger.w("OwnerCheck", "Google window did not open", it)
                result(null)
            }
    }
}

/** Asks for the code of the phone itself. The app never sees it. */
@Composable
internal fun rememberPhoneCode(title: String, onOk: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val ok by rememberUpdatedState(onOk)
    val codeScreen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) ok()
    }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricPrompt.Builder(context)
                .setTitle(title)
                .setAllowedAuthenticators(Authenticators.DEVICE_CREDENTIAL)
                .build()
                .authenticate(
                    CancellationSignal(),
                    context.mainExecutor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = ok()
                    }
                )
        } else {
            val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            @Suppress("DEPRECATION")
            keyguard.createConfirmDeviceCredentialIntent(title, null)?.let(codeScreen::launch)
        }
    }
}
