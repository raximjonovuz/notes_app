package com.example.notes.ui.folders

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notes.NotesApplication
import com.example.notes.data.local.FolderStore
import com.example.notes.data.local.NoteFolder
import com.example.notes.ui.i18n.appStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun NoteFolder.icon(): ImageVector = if (locked) Icons.Filled.Lock else Icons.Filled.Folder

@Composable
private fun app() = LocalContext.current.applicationContext as NotesApplication

/** Makes a folder and gives its name to [onCreated]. */
@Composable
fun NewFolderDialog(onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val s = appStrings().actions.folders
    val app = app()
    val scope = rememberCoroutineScope()
    val unlock = rememberUnlock()
    var locked by rememberSaveable { mutableStateOf(false) }
    NameDialog(
        title = s.new,
        start = "",
        confirm = s.create,
        onDismiss = onDismiss,
        extra = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(value = locked, role = Role.Checkbox) { locked = it }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Checkbox(checked = locked, onCheckedChange = null)
                Column {
                    Text(s.lock, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        s.lockHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        onConfirm = { name ->
            fun create() {
                scope.launch {
                    app.repository.createFolder(name)?.let {
                        if (locked) app.repository.setFolderLocked(it, true)
                        onCreated(it)
                    }
                }
            }
            // Asked first: a lock that this phone cannot open must not be made.
            if (locked) unlock(::create) else create()
        }
    )
}

@Composable
private fun NameDialog(
    title: String,
    start: String,
    confirm: String,
    onDismiss: () -> Unit,
    error: String? = null,
    extra: @Composable () -> Unit = {},
    onConfirm: (String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(start) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        // Only the folder's name is here. A secret window with a keyboard leaves the
        // whole app black in screenshots on Android 16, even after it is closed.
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOff),
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.replace('\n', ' ').take(FolderStore.MAX_NAME) },
                    label = { Text(appStrings().actions.folders.name) },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                )
                extra()
            }
        },
        confirmButton = {
            val keyboard = LocalSoftwareKeyboardController.current
            val focusManager = LocalFocusManager.current
            val scope = rememberCoroutineScope()
            var confirming by remember { mutableStateOf(false) }
            TextButton(
                onClick = {
                    if (!confirming) scope.launch {
                        confirming = true
                        // Still open under the fingerprint screen, the keyboard would swallow the next Back.
                        focusManager.clearFocus()
                        keyboard?.hide()
                        delay(KEYBOARD_CLOSES_MS)
                        onConfirm(name)
                        confirming = false
                    }
                },
                enabled = name.isNotBlank()
            ) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(appStrings().cancel) } }
    )
}

/** Asks where to put notes; an empty name means out of any folder. */
@Composable
fun FolderPickerDialog(onDismiss: () -> Unit, onPicked: (String) -> Unit) {
    val s = appStrings().actions.folders
    val folders by app().repository.folders.collectAsStateWithLifecycle(initialValue = emptyList())
    var making by rememberSaveable { mutableStateOf(false) }
    if (making) {
        NewFolderDialog(onDismiss = { making = false }, onCreated = onPicked)
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.moveTo) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                item { PickerRow(Icons.Filled.Add, s.new) { making = true } }
                items(folders, key = { "f_" + it.name }) { PickerRow(it.icon(), it.name) { onPicked(it.name) } }
                item { PickerRow(Icons.Filled.FolderOff, s.none) { onPicked("") } }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(appStrings().cancel) } }
    )
}

@Composable
private fun PickerRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private const val KEYBOARD_CLOSES_MS = 300L

private enum class FolderAction { RENAME, DELETE }

/** The three dots of an open folder. [onGone] gets the new name, or null after deleting. */
@Composable
fun FolderMenu(folder: String, onChanged: () -> Unit, onGone: (String?) -> Unit) {
    val strings = appStrings()
    val s = strings.actions.folders
    val app = app()
    // Not the screen's scope: renaming closes the screen before the last step.
    val scope = app.applicationScope
    val ui = rememberCoroutineScope()
    val unlock = rememberUnlock()
    val folders by app.repository.folders.collectAsStateWithLifecycle(initialValue = emptyList())
    val locked = folders.any { it.name == folder && it.locked }
    var open by remember { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf<FolderAction?>(null) }
    var nameTaken by remember { mutableStateOf(false) }

    IconButton(onClick = { open = true }) {
        Icon(Icons.Filled.MoreVert, contentDescription = strings.actions.moreOptions)
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(if (locked) s.removeLock else s.lock) },
                onClick = {
                    open = false
                    unlock {
                        scope.launch {
                            app.repository.setFolderLocked(folder, !locked)
                            onChanged()
                        }
                    }
                }
            )
            DropdownMenuItem(
                text = { Text(s.rename) },
                onClick = { open = false; nameTaken = false; asking = FolderAction.RENAME }
            )
            DropdownMenuItem(
                text = { Text(s.delete, color = MaterialTheme.colorScheme.error) },
                onClick = { open = false; asking = FolderAction.DELETE }
            )
        }
    }

    when (asking) {
        FolderAction.RENAME -> NameDialog(
            title = s.rename,
            start = folder,
            confirm = strings.actions.backup.ok,
            error = s.nameTaken.takeIf { nameTaken },
            onDismiss = { asking = null }
        ) { name ->
            ui.launch {
                val done = scope.launch {
                    if (!app.repository.renameFolder(folder, name)) nameTaken = true
                    else asking = null
                }
                done.join()
                if (!nameTaken) {
                    onChanged()
                    onGone(name.trim())
                }
            }
        }
        FolderAction.DELETE -> AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(s.delete) },
            text = { Text(if (locked) s.deleteLockedText else s.deleteText) },
            confirmButton = {
                TextButton(onClick = {
                    asking = null
                    scope.launch {
                        app.repository.deleteFolder(folder)
                        onChanged()
                    }
                    onGone(null)
                }) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { asking = null }) { Text(strings.cancel) } }
        )
        null -> Unit
    }
}
