package com.example.notes.ui.lock

import android.os.Build
import android.os.CancellationSignal
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.example.notes.NotesApplication
import com.example.notes.data.local.AuthStore
import com.example.notes.data.local.NotePin
import com.example.notes.ui.i18n.appStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Step { ENTER, NEW, REPEAT, RESET }

/**
 * Asks for the PIN (or the fingerprint) of the locked notes of [userId] and then
 * calls [onDone]. Where there is no PIN yet, one is made here first; when it is
 * forgotten, it is replaced here. With [change] a new one is always made.
 *
 * Has its own number keys: a system keyboard could remember what was typed.
 */
@Composable
fun PinDialog(
    userId: Int,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    title: String? = null,
    change: Boolean = false
) {
    // A window of its own, to be above the menus and pictures that were open.
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                PinSteps(userId, title, change, onDone)
                IconButton(onClick = onCancel, modifier = Modifier.padding(4.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = appStrings().back)
                }
            }
        }
    }
}

@Composable
private fun PinSteps(userId: Int, title: String?, change: Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    val s = appStrings().actions.lock
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf<Step?>(null) }
    var firstPin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var afterReset by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val repository = (context.applicationContext as NotesApplication).repository
        step = when {
            NotePin.isSet(context, userId) -> Step.ENTER
            // Notes locked on another phone: whoever holds this one has to show that they are theirs.
            repository.pinNeedsOwner(userId) -> Step.RESET
            else -> Step.NEW
        }
    }

    when (step) {
        null -> Unit
        Step.ENTER -> EnterPin(
            userId = userId,
            title = if (change) s.enterOld else title ?: s.enter,
            withFingerprint = !change,
            onForgot = { step = Step.RESET },
            onOpen = {
                Fingerprint.trust(context, userId)
                if (change) step = Step.NEW else onDone()
            }
        )
        Step.NEW -> NumberPad(
            title = s.new,
            text = listOfNotNull(s.newText, s.newGuestText.takeIf { userId == 0 && !change }).joinToString("\n\n"),
            message = message,
            onEnter = {
                firstPin = it
                message = null
                step = Step.REPEAT
            }
        )
        Step.REPEAT -> NumberPad(
            title = s.repeat,
            onEnter = { pin ->
                if (pin != firstPin) {
                    message = s.mismatch
                    step = Step.NEW
                } else {
                    scope.launch {
                        NotePin.set(context, userId, pin, afterReset)
                        if (!change) Fingerprint.forget(userId)
                        Fingerprint.trust(context, userId)
                        Toast.makeText(context, s.saved, Toast.LENGTH_SHORT).show()
                        onDone()
                    }
                }
            }
        )
        Step.RESET -> ResetPin(userId) {
            afterReset = NotePin.isSet(context, userId)
            step = Step.NEW
        }
    }
}

@Composable
private fun EnterPin(
    userId: Int,
    title: String,
    withFingerprint: Boolean,
    onForgot: () -> Unit,
    onOpen: () -> Unit
) {
    val context = LocalContext.current
    val s = appStrings().actions.lock
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val open by rememberUpdatedState(onOpen)
    var message by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var waitMs by remember { mutableLongStateOf(NotePin.waitMs(context, userId)) }
    val fingerprint = remember { withFingerprint && Fingerprint.isReady(context, userId) }
    val stop = remember { CancellationSignal() }

    fun finish(resetWasRunning: Boolean) {
        if (resetWasRunning) Toast.makeText(context, s.resetStopped, Toast.LENGTH_LONG).show()
        open()
    }
    fun askFingerprint() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || stop.isCanceled) return
        Fingerprint.ask(context, userId, title, s.usePin, stop) {
            val resetWasRunning = NotePin.resetLeftMs(context, userId) != null
            NotePin.opened(context, userId)
            finish(resetWasRunning)
        }
    }
    if (fingerprint) {
        LaunchedEffect(Unit) { lifecycle.withResumed { askFingerprint() } }
        DisposableEffect(Unit) { onDispose { stop.cancel() } }
    }
    LaunchedEffect(waitMs > 0) {
        while (waitMs > 0) {
            delay(500)
            waitMs = NotePin.waitMs(context, userId)
        }
    }

    NumberPad(
        title = title,
        icon = Icons.Filled.Lock,
        message = if (waitMs > 0) s.tooMany(s.time(waitMs)) else message,
        enabled = waitMs <= 0 && !checking,
        onFingerprint = if (fingerprint) ::askFingerprint else null,
        onEnter = { pin ->
            checking = true
            scope.launch {
                val resetWasRunning = NotePin.resetLeftMs(context, userId) != null
                val result = NotePin.check(context, userId, pin)
                waitMs = NotePin.waitMs(context, userId)
                message = when (result) {
                    NotePin.Check.WRONG -> s.wrong
                    NotePin.Check.BROKEN -> s.broken
                    else -> null
                }
                checking = false
                if (result == NotePin.Check.OK) finish(resetWasRunning)
            }
        }
    ) {
        TextButton(onClick = onForgot) { Text(s.forgot) }
    }
}

/** Shows that this is the owner, then lets a new PIN be made. Deletes nothing. */
@Composable
private fun ResetPin(userId: Int, onOwner: () -> Unit) {
    val context = LocalContext.current
    val s = appStrings().actions.lock
    val changes by NotePin.changes.collectAsState()
    val email = remember { AuthStore.getActive(context)?.takeIf { it.userId == userId && userId != 0 }?.email }
    var message by remember { mutableStateOf<String?>(null) }
    var leftMs by remember(changes) { mutableStateOf(NotePin.resetLeftMs(context, userId)) }
    // Read again on every return: the screen lock may have been set meanwhile.
    val byPhone = NotePin.phoneCodeCounts(context, userId)

    LaunchedEffect(changes) {
        while ((leftMs ?: 0) > 0) {
            delay(1_000)
            leftMs = NotePin.resetLeftMs(context, userId)
        }
    }

    val askPhone = rememberPhoneCode(s.resetTitle, onOwner)
    fun afterAccount() = when {
        NotePin.phoneCodeCounts(context, userId) -> askPhone()
        NotePin.resetLeftMs(context, userId) == null -> NotePin.startReset(context, userId)
        NotePin.resetLeftMs(context, userId) == 0L -> onOwner()
        else -> Unit
    }
    val askGoogle = rememberGoogleEmail { chosen ->
        when {
            chosen == null -> message = s.googleFailed
            !chosen.equals(email, ignoreCase = true) -> message = s.otherAccount(email.orEmpty())
            else -> {
                message = null
                afterAccount()
            }
        }
    }

    val left = leftMs
    val waiting = !byPhone && left != null && left > 0
    Page {
        Heading(
            icon = Icons.Filled.Lock,
            title = if (NotePin.isSet(context, userId)) s.resetTitle else s.noPinTitle,
            text = listOfNotNull(
                if (waiting) s.resetWaiting(s.time(left!!)) else null,
                if (!waiting && email != null) s.resetGoogle(email) else null,
                if (!waiting && email == null && byPhone) s.resetPhone else null,
                if (!byPhone && left == null) s.resetWait else null,
                if (waiting && NotePin.isSet(context, userId)) s.resetOldPin else null
            ).joinToString("\n\n")
        )
        Message(message)
        if (!waiting) {
            Button(onClick = { if (email != null) askGoogle() else afterAccount() }) {
                Text(
                    when {
                        email != null -> s.confirmGoogle
                        byPhone -> s.confirmPhone
                        left == null -> s.startReset
                        else -> s.setNew
                    }
                )
            }
        }
    }
}

@Composable
private fun NumberPad(
    title: String,
    text: String? = null,
    icon: ImageVector? = null,
    message: String? = null,
    enabled: Boolean = true,
    onFingerprint: (() -> Unit)? = null,
    onEnter: (String) -> Unit,
    below: @Composable () -> Unit = {}
) {
    val s = appStrings().actions.lock
    // Not saved with the screen: it must not get into the system's hands.
    var pin by remember(title) { mutableStateOf("") }
    Page {
        Heading(icon, title, text)
        Spacer(Modifier.height(20.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .height(14.dp)
                .clearAndSetSemantics {
                    contentDescription = s.entered(pin.length)
                    liveRegion = LiveRegionMode.Polite
                }
        ) {
            repeat(maxOf(pin.length, NotePin.MIN_LENGTH)) {
                Box(
                    Modifier.size(12.dp).background(
                        if (it < pin.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape
                    )
                )
            }
        }
        Message(message)
        listOf("123", "456", "789").forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(vertical = 5.dp)) {
                row.forEach { digit -> Digit(digit, enabled) { if (pin.length < NotePin.MAX_LENGTH) pin += digit } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(vertical = 5.dp)) {
            Box(Modifier.size(KEY_SIZE), contentAlignment = Alignment.Center) {
                if (onFingerprint != null) {
                    IconButton(onClick = onFingerprint) {
                        Icon(
                            Icons.Filled.Fingerprint,
                            contentDescription = s.fingerprint,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
            Digit('0', enabled) { if (pin.length < NotePin.MAX_LENGTH) pin += '0' }
            Box(Modifier.size(KEY_SIZE), contentAlignment = Alignment.Center) {
                IconButton(onClick = { pin = pin.dropLast(1) }, enabled = pin.isNotEmpty()) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = s.deleteDigit)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            enabled = enabled && pin.length >= NotePin.MIN_LENGTH,
            onClick = {
                val given = pin
                pin = ""
                onEnter(given)
            }
        ) { Text(s.next) }
        below()
    }
}

private val KEY_SIZE = 68.dp

@Composable
private fun Digit(digit: Char, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
        modifier = Modifier.size(KEY_SIZE)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(digit.toString(), style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 24.dp),
            content = content
        )
    }
}

@Composable
private fun Heading(icon: ImageVector?, title: String, text: String?) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(14.dp))
    }
    Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    if (!text.isNullOrEmpty()) {
        Spacer(Modifier.height(10.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** Keeps its place, so that the keys do not jump under the finger. */
@Composable
private fun Message(text: String?) {
    Box(Modifier.heightIn(min = 52.dp).padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        if (text != null) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}
