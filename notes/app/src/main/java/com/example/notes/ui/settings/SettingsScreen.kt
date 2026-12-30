package com.example.notes.ui.settings

import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import com.example.notes.R
import android.app.Application
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.notes.BuildConfig
import com.example.notes.data.local.AuthStore
import com.example.notes.ui.auth.AuthViewModel
import com.example.notes.ui.i18n.AppLanguage
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.ui.i18n.appStrings
import com.example.notes.ui.theme.ThemeManager
import com.example.notes.ui.theme.ThemeMode
import com.example.notes.ui.theme.notesHeaderBackground

/* =====================================================================
 *  V6 — Theme redesign · Settings
 *
 *  Restructured into M3 "grouped settings" sections: a small
 *  `labelLarge` header in the primary color, followed by a rounded
 *  `surfaceContainer` card that holds the rows. Every row has a
 *  leading icon in a tinted circle, a title, an optional subtitle and
 *  a trailing affordance (switch / value / chevron).
 *
 *  New: a System / Light / Dark theme selector (segmented buttons,
 *  default = System) and an optional "use device colors" switch that
 *  is only offered on Android 12+ (Material You). Dynamic color is
 *  OFF by default so the Deep Forest brand wins.
 * ===================================================================== */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLoginClick: () -> Unit = {},
    /** Called after the active account is removed and no other accounts remain. */
    onRequireLogin: () -> Unit = {}
) {
    var selectedMode by remember { mutableStateOf(ThemeManager.themeMode) }
    val selectedLanguage = LanguageManager.language
    val s = appStrings()

    val context = LocalContext.current
    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.factory(context.applicationContext as Application)
    )
    val authState by authViewModel.state.collectAsStateWithLifecycle()
    val sessionExpired by AuthStore.sessionExpired.collectAsStateWithLifecycle()
    var dailyReminder by remember { mutableStateOf(com.example.notes.work.ReminderConfig.isEnabled(context)) }
    val askForNotifications = com.example.notes.ui.components.rememberNotificationRequest()
    var confirmDeleteAccount by remember { mutableStateOf(false) }
    var deletingAccount by remember { mutableStateOf(false) }

    if (confirmDeleteAccount) {
        AlertDialog(
            onDismissRequest = { if (!deletingAccount) confirmDeleteAccount = false },
            title = { Text(s.deleteAccountTitle) },
            text = { Text(authState.activeEmail.orEmpty() + "\n\n" + s.deleteAccountBody) },
            confirmButton = {
                TextButton(
                    enabled = !deletingAccount,
                    onClick = {
                        deletingAccount = true
                        val app = context.applicationContext as com.example.notes.NotesApplication
                        authViewModel.deleteAccount(app.database.noteDao()) { ok ->
                            deletingAccount = false
                            confirmDeleteAccount = false
                            android.widget.Toast.makeText(
                                context,
                                if (ok) s.accountDeleted else s.deleteAccountFailed,
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                            if (ok && AuthStore.getActive(context) == null) onRequireLogin()
                        }
                    }
                ) { Text(s.deleteAccount, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(enabled = !deletingAccount, onClick = { confirmDeleteAccount = false }) {
                    Text(s.cancel)
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = s.settings,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = s.back
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = notesHeaderBackground(),
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        containerColor = notesHeaderBackground()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp)
        ) {
            /* ---------------- Appearance ---------------- */
            SectionHeader(title = s.appearanceSection)

            SettingsGroup {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBadge(icon = Icons.Filled.Palette)
                        Spacer(Modifier.size(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.themeTitle,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when (selectedMode) {
                                    ThemeMode.SYSTEM -> s.themeFollowSystem
                                    ThemeMode.LIGHT -> s.themeAlwaysLight
                                    ThemeMode.DARK -> s.themeAlwaysDark
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val options = listOf(
                            ThemeMode.SYSTEM to s.themeSystem,
                            ThemeMode.LIGHT to s.themeLight,
                            ThemeMode.DARK to s.themeDark
                        )
                        options.forEach { (mode, label) ->
                            val isSelected = selectedMode == mode
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        selectedMode = mode
                                        ThemeManager.setMode(context, mode)
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Mini UI preview card
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when (mode) {
                                                    ThemeMode.LIGHT -> androidx.compose.ui.graphics.Color(0xFFF7F8FA)
                                                    ThemeMode.DARK -> androidx.compose.ui.graphics.Color(0xFF1B1D22)
                                                    ThemeMode.SYSTEM -> androidx.compose.ui.graphics.Color(0xFFF7F8FA)
                                                }
                                            )
                                    ) {
                                        if (mode == ThemeMode.SYSTEM) {
                                            Row(modifier = Modifier.fillMaxSize()) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxSize()
                                                        .background(androidx.compose.ui.graphics.Color(0xFFF7F8FA))
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxSize()
                                                        .background(androidx.compose.ui.graphics.Color(0xFF1B1D22))
                                                )
                                            }
                                        }
                                        // Mini header bar + accent pill inside preview
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(7.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.55f)
                                                    .height(6.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.85f)
                                                    .height(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (mode == ThemeMode.DARK) {
                                                            androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f)
                                                        } else {
                                                            androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.14f)
                                                        }
                                                    )
                                            )
                                        }
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(4.dp)
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )

                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBadge(icon = Icons.Filled.Language)
                        Spacer(Modifier.size(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.languageTitle,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = s.languageSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                val isSelected = selectedLanguage == lang
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.surface
                                    } else {
                                        androidx.compose.ui.graphics.Color.Transparent
                                    },
                                    shadowElevation = if (isSelected) 2.dp else 0.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(11.dp))
                                        .clickable {
                                            LanguageManager.setLanguage(context, lang)
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = lang.nativeName,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            /* ---------------- Account ---------------- */
            SectionHeader(title = s.accountSection)

            SettingsGroup {
                if (authState.savedAccounts.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBadge(icon = Icons.Filled.Person)
                        Spacer(Modifier.size(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.notSignedIn,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = s.signInToSyncSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    SettingsGroupAction(
                        label = s.signIn,
                        icon = Icons.Filled.Add,
                        onClick = onLoginClick
                    )
                } else {
                    authState.savedAccounts.forEachIndexed { index, session ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                        AccountRow(
                            session = session,
                            isActive = session.email == authState.activeEmail,
                            activeLabel = s.activeAccountBadge,
                            switchLabel = s.tapToSwitch,
                            onSwitch = {
                                if (session.email != authState.activeEmail) {
                                    authViewModel.switchAccount(session.email)
                                }
                            }
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    SettingsGroupAction(
                        label = s.addAccount,
                        icon = Icons.Filled.Add,
                        onClick = onLoginClick
                    )
                    if (authState.activeEmail != null) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        SettingsGroupAction(
                            label = s.deleteAccount,
                            icon = Icons.Filled.DeleteForever,
                            onClick = {
                                // The server has to recognise the user to delete the account.
                                if (sessionExpired) onLoginClick() else confirmDeleteAccount = true
                            },
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            /* ---------------- Notifications ---------------- */
            Spacer(Modifier.height(24.dp))
            SettingsGroup {
                SettingsSwitchRow(
                    icon = Icons.Filled.Notifications,
                    title = s.dailyReminderTitle,
                    subtitle = s.dailyReminderSubtitle,
                    checked = dailyReminder,
                    onCheckedChange = { enabled ->
                        dailyReminder = enabled
                        com.example.notes.work.ReminderConfig.setEnabled(context, enabled)
                        if (enabled) askForNotifications()
                    }
                )
            }

            /* ---------------- Widget ---------------- */
            if (remember { com.example.notes.widget.NotesWidget.canPin(context) }) {
                Spacer(Modifier.height(12.dp))
                SettingsGroup {
                    SettingsClickableRow(
                        icon = Icons.Filled.Widgets,
                        title = s.actions.widgetAdd,
                        subtitle = s.actions.widgetAddHint,
                        onClick = {
                            context.startActivity(
                                Intent(context, com.example.notes.widget.WidgetNoteActivity::class.java)
                            )
                        }
                    )
                }
            }

            /* ---------------- Notes PIN ---------------- */
            val lock = s.actions.lock
            val lockUser = remember(authState.activeEmail) { AuthStore.getActive(context)?.userId ?: 0 }
            val pinChanges by com.example.notes.data.local.NotePin.changes.collectAsStateWithLifecycle()
            val hasPin = remember(pinChanges, lockUser) { com.example.notes.data.local.NotePin.isSet(context, lockUser) }
            val resetAt = remember(pinChanges, lockUser) { com.example.notes.data.local.NotePin.resetAt(context, lockUser) }
            var pinDialog by remember { mutableStateOf(false) }
            if (pinDialog) {
                com.example.notes.ui.lock.PinDialog(
                    userId = lockUser,
                    change = remember { hasPin },
                    onCancel = { pinDialog = false },
                    onDone = { pinDialog = false }
                )
            }
            SectionHeader(title = lock.section)

            SettingsGroup {
                SettingsClickableRow(
                    icon = Icons.Filled.Lock,
                    title = lock.pin,
                    subtitle = when {
                        !hasPin -> lock.pinNotSet
                        resetAt != null -> lock.pinResetOn(
                            android.text.format.DateFormat.getDateFormat(context).format(java.util.Date(resetAt))
                        ) + ". " + lock.pinChange
                        else -> lock.pinChange
                    },
                    onClick = { pinDialog = true }
                )
            }

            /* ---------------- Backup ---------------- */
            SectionHeader(title = s.actions.backup.title)

            BackupSection { working, onSave, onRestore ->
                SettingsGroup {
                    SettingsClickableRow(
                        icon = Icons.Filled.Save,
                        title = s.actions.backup.save,
                        subtitle = if (working) s.actions.backup.working else s.actions.backup.saveHint,
                        onClick = { if (!working) onSave() }
                    )
                    SettingsClickableRow(
                        icon = Icons.Filled.Restore,
                        title = s.actions.backup.restore,
                        subtitle = s.actions.backup.restoreHint,
                        onClick = { if (!working) onRestore() }
                    )
                }
            }

            /* ---------------- Contact ---------------- */
            SectionHeader(title = s.contactSection)

            SettingsGroup {
                SettingsClickableRow(
                    icon = Icons.AutoMirrored.Filled.Send,
                    title = s.telegramTitle,
                    subtitle = "@raximjonov_admin",
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/raximjonov_admin"))
                        context.startActivity(intent)
                    }
                )
            }

            /* ---------------- About ---------------- */
            SectionHeader(title = s.aboutSection)

            SettingsGroup {
                InfoRow(
                    icon = Icons.Filled.Info,
                    title = s.versionTitle,
                    value = BuildConfig.VERSION_NAME
                )
            }

            StudioSign()
        }
    }
}

/** Who made the app, as at the foot of the opening scene. */
@Composable
private fun StudioSign() {
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.studio),
            contentDescription = null,
            colorFilter = ColorFilter.tint(grey),
            modifier = Modifier.size(28.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text("RAXIMJONOV", style = MaterialTheme.typography.labelLarge, letterSpacing = 3.sp, color = grey)
        Text("STUDIO", style = MaterialTheme.typography.labelSmall, letterSpacing = 4.sp, color = grey)
    }
}

/* =====================================================================
 *  Building blocks
 * ===================================================================== */

/** Small uppercase-ish section label, M3 style. */
@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp)
    )
}

/** Rounded container that groups a set of settings rows. */
@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column { content() }
    }
}

/** Tinted circle holding a leading icon. 40dp visual, 48dp row height. */
@Composable
private fun SettingsIconBadge(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** Row with a leading icon, title, subtitle and a trailing switch. */
@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconBadge(icon = icon)
        Spacer(Modifier.size(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

/** Row with a leading icon, a title and a trailing value string. */
@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconBadge(icon = icon)
        Spacer(Modifier.size(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Clickable row with a leading icon, title, subtitle and action. */
@Composable
private fun SettingsClickableRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconBadge(icon = icon)
        Spacer(Modifier.size(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Full-width tappable action row inside a group (no leading badge). */
@Composable
private fun SettingsGroupAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = tint
        )
    }
}

/* =====================================================================
 *  Account row
 * ===================================================================== */

@Composable
private fun AccountRow(
    session: AuthStore.Session,
    isActive: Boolean,
    activeLabel: String,
    switchLabel: String,
    onSwitch: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSwitch() }
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (isActive)
                        MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.secondaryContainer
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = session.email.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = if (isActive)
                    MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        Spacer(Modifier.size(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = session.email,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = if (isActive) activeLabel else switchLabel,
                style = MaterialTheme.typography.bodySmall,
                color = if (isActive)
                    MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isActive) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = activeLabel,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
