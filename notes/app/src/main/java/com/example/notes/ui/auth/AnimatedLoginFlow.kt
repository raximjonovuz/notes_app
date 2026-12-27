package com.example.notes.ui.auth

import android.app.Activity
import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.notes.data.local.AuthStore
import com.example.notes.ui.i18n.AppLanguage
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.ui.i18n.appStrings
import com.example.notes.ui.splash.AnimatedNotesVector
import com.example.notes.ui.theme.Forest700
import com.example.notes.ui.theme.Forest800
import com.example.notes.ui.theme.Forest900
import com.example.notes.ui.theme.Forest950
import com.example.notes.ui.theme.Mist100
import com.example.notes.ui.theme.Sage400
import com.example.notes.util.Logger
import com.google.android.gms.auth.api.identity.BeginSignInRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.SignInClient
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.delay

internal const val WEB_CLIENT_ID = "506282696730-jmrbedtsp0ce2onj5q5uo5hcg8k89lo6.apps.googleusercontent.com"

@Composable
fun AnimatedLoginFlow(
    onAuthenticated: () -> Unit,
    onBack: () -> Unit,
    isEntryPoint: Boolean = false,
    startAsSplash: Boolean = true
) {
    val context = LocalContext.current
    val s = appStrings()
    val currentLanguage = LanguageManager.language
    val viewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.factory(context.applicationContext as Application)
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    val haptic = LocalHapticFeedback.current

    var isSplashPhase by remember { mutableStateOf(startAsSplash) }
    var contentVisible by remember { mutableStateOf(!startAsSplash) }

    // Shake animation on error
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(state.errorMessage) {
        if (state.errorMessage != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            for (i in 0..2) {
                shakeOffset.animateTo(10f, tween(40))
                shakeOffset.animateTo(-10f, tween(40))
            }
            shakeOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
        }
    }

    LaunchedEffect(Unit) {
        if (startAsSplash) {
            delay(400)
            isSplashPhase = false
            delay(120)
            contentVisible = true
        } else {
            contentVisible = true
        }
    }

    // Google Identity One-Tap Client (uses Web Client ID — immune to package name changes!)
    val oneTapClient: SignInClient = remember(context) { Identity.getSignInClient(context) }
    var inFlight by remember { mutableStateOf(false) }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        inFlight = false
        Logger.d(
            "AnimatedLoginFlow",
            "GoogleSignIn launcher result: code=${result.resultCode}, intent=${result.data}"
        )
        val credential = try {
            oneTapClient.getSignInCredentialFromIntent(result.data)
        } catch (e: ApiException) {
            Logger.w("AnimatedLoginFlow", "getSignInCredential failed status=${e.statusCode}", e)
            viewModel.clearGoogleError()
            return@rememberLauncherForActivityResult
        }
        val idToken = credential.googleIdToken
        Logger.d(
            "AnimatedLoginFlow",
            "getSignInCredential succeeded: email=${credential.id}, hasToken=${idToken != null}"
        )
        if (idToken != null) {
            viewModel.submitGoogle(idToken)
        } else {
            viewModel.setGoogleError(LanguageManager.currentStrings(context).googleNoTokenError)
        }
    }

    fun launchGoogleSignIn() {
        if (inFlight) return
        inFlight = true
        viewModel.beginGoogleAttempt()

        val signInRequest = BeginSignInRequest.builder()
            .setGoogleIdTokenRequestOptions(
                BeginSignInRequest.GoogleIdTokenRequestOptions.builder()
                    .setSupported(true)
                    .setServerClientId(WEB_CLIENT_ID)
                    .setFilterByAuthorizedAccounts(false)
                    .build()
            )
            .setAutoSelectEnabled(false)
            .build()

        oneTapClient.beginSignIn(signInRequest)
            .addOnSuccessListener { result ->
                Logger.d("AnimatedLoginFlow", "beginSignIn succeeded, launching picker")
                val request = IntentSenderRequest.Builder(result.pendingIntent.intentSender).build()
                googleSignInLauncher.launch(request)
            }
            .addOnFailureListener { e ->
                Logger.w("AnimatedLoginFlow", "beginSignIn failed", e)
                inFlight = false
                viewModel.setGoogleError(
                    LanguageManager.currentStrings(context).googleUnavailableError(e.localizedMessage ?: e.message ?: "")
                )
            }
    }

    LaunchedEffect(state.completedLogins) {
        if (state.completedLogins > 0) onAuthenticated()
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.DisposableEffect(view) {
            val window = (context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
            }
            onDispose {
                if (window != null) {
                    val lightIcons = !com.example.notes.ui.theme.ThemeManager.darkMode
                    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = lightIcons
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9FBF9))
    ) {
        val screenHeight = maxHeight

        val targetHeaderHeight = if (isSplashPhase) screenHeight else 270.dp
        val animatedHeaderHeight by animateDpAsState(
            targetValue = targetHeaderHeight,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            label = "headerHeight"
        )

        val animatedCornerRadius by animateDpAsState(
            targetValue = if (isSplashPhase) 0.dp else 40.dp,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            label = "cornerRadius"
        )

        val vectorSize by animateDpAsState(
            targetValue = if (isSplashPhase) 140.dp else 95.dp,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            label = "vectorSize"
        )

        // 1. TOP HEADER (Morphing Background Card)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(animatedHeaderHeight)
                .shadow(
                    elevation = if (isSplashPhase) 0.dp else 14.dp,
                    shape = RoundedCornerShape(bottomStart = animatedCornerRadius, bottomEnd = animatedCornerRadius)
                )
                .clip(RoundedCornerShape(bottomStart = animatedCornerRadius, bottomEnd = animatedCornerRadius))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Forest950, Forest900, Forest800)
                    )
                )
                .statusBarsPadding()
        ) {
            if (isSplashPhase) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AnimatedNotesVector(
                        sizeDp = vectorSize,
                        tintColor = Sage400,
                        accentColor = Mist100,
                        primaryColor = Forest700
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "Notes.",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.8).sp
                        ),
                        color = Color.White
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = s.splashTagline,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            letterSpacing = 0.2.sp
                        ),
                        color = Mist100.copy(alpha = 0.85f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (!isEntryPoint) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = s.back,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }

                        // Compact language switcher pill (UZ / RU / EN)
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = s.languageTitle,
                                tint = Mist100,
                                modifier = Modifier
                                    .padding(start = 4.dp, end = 2.dp)
                                    .size(15.dp)
                            )
                            AppLanguage.entries.forEach { lang ->
                                val selected = currentLanguage == lang
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) Color.White else Color.Transparent
                                        )
                                        .clickable {
                                            LanguageManager.setLanguage(context, lang)
                                        }
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = lang.shortLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        ),
                                        color = if (selected) Forest950 else Color.White
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Notes.",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 30.sp,
                                    letterSpacing = (-0.5).sp
                                ),
                                color = Color.White
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = s.loginSubtitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = Mist100.copy(alpha = 0.88f)
                            )
                        }

                        AnimatedNotesVector(
                            sizeDp = vectorSize,
                            tintColor = Sage400,
                            accentColor = Mist100,
                            primaryColor = Forest700,
                            isPreCompleted = true,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
            }
        }

        // 2. STAGGERED FORM CONTENT (Exact 5-frame = 83ms timing per Motion Spec)
        if (!isSplashPhase) {
            val googleInteractionSource = remember { MutableInteractionSource() }
            val isGooglePressed by googleInteractionSource.collectIsPressedAsState()
            val googleButtonScale by animateFloatAsState(
                targetValue = if (isGooglePressed) 0.96f else 1.0f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "googleButtonScale"
            )
            LaunchedEffect(isGooglePressed) {
                if (isGooglePressed) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 270.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Stagger 1 (t = 0ms): Welcome title
                AnimatedVisibility(
                    visible = contentVisible,
                    enter = fadeIn(tween(380, delayMillis = 0, easing = FastOutSlowInEasing)) +
                            slideInVertically(
                                initialOffsetY = { 70 },
                                animationSpec = spring(stiffness = Spring.StiffnessLow)
                            )
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = s.welcomeTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = Forest950
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = s.welcomeBody,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                            color = Color(0xFF5F6368)
                        )
                    }
                }

                Spacer(Modifier.height(32.dp))

                // Stagger 2 (t = 83ms, 5 frames later): Google Continue Button with 0.96x press scale & error shake
                AnimatedVisibility(
                    visible = contentVisible,
                    enter = fadeIn(tween(380, delayMillis = 83, easing = FastOutSlowInEasing)) +
                            slideInVertically(
                                initialOffsetY = { 80 },
                                animationSpec = spring(stiffness = Spring.StiffnessLow)
                            )
                ) {
                    Surface(
                        onClick = { launchGoogleSignIn() },
                        interactionSource = googleInteractionSource,
                        enabled = !state.isGoogleLoading && !inFlight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .graphicsLayer {
                                scaleX = googleButtonScale
                                scaleY = googleButtonScale
                                translationX = shakeOffset.value
                            },
                        shape = RoundedCornerShape(28.dp),
                        color = Color.White,
                        shadowElevation = 3.dp,
                        border = BorderStroke(1.dp, Color(0xFFDADCE0))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (state.isGoogleLoading || inFlight) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(24.dp),
                                    color = Color(0xFF1A73E8)
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    text = s.connectingToGoogle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                    color = Forest950
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF4285F4)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "G",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    text = s.continueWithGoogle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Forest950
                                )
                            }
                        }
                    }
                }

                // Error message banner (shakes with button)
                if (state.errorMessage != null) {
                    Spacer(Modifier.height(16.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationX = shakeOffset.value },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFFDAD6),
                        contentColor = Color(0xFF410002)
                    ) {
                        Text(
                            text = state.errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Stagger 3 (t = 166ms, 10 frames later): Guest / Skip Button
                AnimatedVisibility(
                    visible = contentVisible,
                    enter = fadeIn(tween(380, delayMillis = 166, easing = FastOutSlowInEasing)) +
                            slideInVertically(
                                initialOffsetY = { 85 },
                                animationSpec = spring(stiffness = Spring.StiffnessLow)
                            )
                ) {
                    OutlinedButton(
                        onClick = onAuthenticated,
                        shape = RoundedCornerShape(28.dp),
                        border = BorderStroke(1.dp, Color(0xFFE0E2EC)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = s.continueAsGuest,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = Color(0xFF44474E)
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = Color(0xFF44474E)
                        )
                    }
                }

                Spacer(Modifier.height(36.dp))

                // Stagger 4 (t = 250ms, 15 frames later): Security & Privacy badge
                AnimatedVisibility(
                    visible = contentVisible,
                    enter = fadeIn(tween(400, delayMillis = 250, easing = FastOutSlowInEasing))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = Forest700,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = s.encryptedAndPrivate,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Forest700
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = s.privacyNotice,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                            color = Color(0xFF8E919A),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Saved Accounts if previously logged in
                if (state.savedAccounts.isNotEmpty()) {
                    Spacer(Modifier.height(28.dp))
                    Text(
                        text = s.savedAccounts,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF44474E),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    )
                    state.savedAccounts.forEach { session ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    if (session.expired) {
                                        // Its token is no longer valid; ask Google for a new one.
                                        launchGoogleSignIn()
                                    } else {
                                        viewModel.switchAccount(session.email) {
                                            onAuthenticated()
                                        }
                                    }
                                },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, Color(0xFFE0E2EC))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = session.email,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = Forest950
                                    )
                                    Text(
                                        text = s.tapToSwitch,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF8E919A)
                                    )
                                }
                                IconButton(onClick = { viewModel.removeAccount(session.email) }) {
                                    Icon(
                                        imageVector = Icons.Default.Email,
                                        contentDescription = appStrings().actions.removeAccount,
                                        tint = Color(0xFF8E919A),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
