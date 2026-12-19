package com.jomoj.app.ui.detail

import com.jomoj.app.ui.vault.relockLabel
import com.jomoj.app.data.RelockChoices
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jomoj.app.R
import com.jomoj.app.container
import com.jomoj.app.data.BadgeColors
import com.jomoj.app.data.Clone
import com.jomoj.app.data.NotificationMode
import com.jomoj.app.ui.JomojViewModel
import com.jomoj.app.ui.LocalAuthGate
import com.jomoj.app.ui.ShortcutHelper
import com.jomoj.app.ui.components.ChoiceCard
import com.jomoj.app.ui.components.CloneIcon
import com.jomoj.app.ui.components.ColorDot
import com.jomoj.app.ui.components.RowDivider
import com.jomoj.app.ui.components.SectionLabel
import com.jomoj.app.ui.components.SettingRow
import com.jomoj.app.ui.components.SettingsGroup
import com.jomoj.app.ui.components.SwitchRow
import com.jomoj.app.ui.theme.Jomoj

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloneDetailScreen(vm: JomojViewModel, id: Long, snackbar: SnackbarHostState, onBack: () -> Unit) {
    val context = LocalContext.current
    val flow = remember(id) { context.container.repository.clone(id) }
    val clone by flow.collectAsState(initial = null)
    val c = clone ?: return
    val appLabel = remember(c.packageName) { vm.engine.appLabel(c.packageName) }
    val gate = LocalAuthGate.current
    var name by remember(c.id) { mutableStateOf(c.displayName) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val save: (Clone) -> Unit = { vm.update(it) }

    // Persist the name when leaving the screen or after typing pauses.
    LaunchedEffect(name) {
        kotlinx.coroutines.delay(500)
        if (name.isNotBlank() && name != c.displayName) save(c.copy(displayName = name.trim()))
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.clone_settings)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, Jomoj.colors.danger.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Jomoj.colors.danger),
                ) { Text(stringResource(R.string.delete_clone)) }
                Button(
                    onClick = { if (c.locked || c.inVault) gate.require { vm.launch(c) } else vm.launch(c) },
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = MaterialTheme.shapes.medium,
                ) { Text(stringResource(R.string.open_clone)) }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                CloneIcon(c.packageName, c.number, Color(c.badgeColor), size = 64.dp)
                Spacer(Modifier.width(16.dp))
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(32) },
                    label = { Text(stringResource(R.string.clone_name)) },
                    supportingText = { Text("$appLabel #${c.number}") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedBorderColor = Jomoj.colors.line,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }

            SectionLabel(stringResource(R.string.badge_colour))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BadgeColors.forEach { col -> ColorDot(Color(col), c.badgeColor == col) { save(c.copy(badgeColor = col)) } }
            }

            SectionLabel(stringResource(R.string.notifications))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceCard(stringResource(R.string.notif_full), stringResource(R.string.notif_full_sub), c.notificationMode == NotificationMode.FULL) {
                    save(c.copy(notificationMode = NotificationMode.FULL))
                }
                ChoiceCard(stringResource(R.string.notif_generic), stringResource(R.string.notif_generic_sub), c.notificationMode == NotificationMode.GENERIC) {
                    save(c.copy(notificationMode = NotificationMode.GENERIC))
                }
                ChoiceCard(stringResource(R.string.notif_none), stringResource(R.string.notif_none_sub), c.notificationMode == NotificationMode.NONE) {
                    save(c.copy(notificationMode = NotificationMode.NONE))
                }
            }
            Spacer(Modifier.height(12.dp))
            SettingsGroup {
                SwitchRow(stringResource(R.string.mute_clone), stringResource(R.string.mute_clone_sub), Icons.Outlined.NotificationsOff, c.muted) {
                    save(c.copy(muted = it))
                }
            }

            SectionLabel(stringResource(R.string.protection))
            SettingsGroup {
                SwitchRow(stringResource(R.string.hide_in_vault), stringResource(R.string.hide_in_vault_sub), Icons.Outlined.VisibilityOff, c.inVault) { v ->
                    gate.require { save(c.copy(inVault = v)) }
                }
                RowDivider()
                SwitchRow(stringResource(R.string.lock_clone), stringResource(R.string.lock_clone_sub), Icons.Outlined.Lock, c.locked) { v ->
                    gate.require { save(c.copy(locked = v)) }
                }
                RowDivider()
                SettingRow(stringResource(R.string.add_shortcut), stringResource(R.string.add_shortcut_sub), Icons.Outlined.AddToHomeScreen,
                    onClick = {
                        val ok = ShortcutHelper.requestPin(context, c, appLabel)
                        vm.message(context.getString(if (ok) R.string.shortcut_added else R.string.shortcut_unsupported))
                    }) { Text(stringResource(R.string.add), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) }
            }

            if (c.locked || c.inVault) {
                SectionLabel(stringResource(R.string.relock_title))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RelockChoices.forEach { secs ->
                        FilterChip(selected = c.relockSeconds == secs, onClick = { save(c.copy(relockSeconds = secs)) },
                            label = { Text(relockLabel(secs)) })
                    }
                }
                Spacer(Modifier.height(12.dp))
                SettingsGroup {
                    SwitchRow(stringResource(R.string.vnotif_unlocked), stringResource(R.string.vnotif_unlocked_sub), Icons.Outlined.Notifications,
                        c.normalWhileUnlocked) { save(c.copy(normalWhileUnlocked = it)) }
                }
            }

            SectionLabel(appLabel)
            SettingsGroup {
                SettingRow(stringResource(R.string.stop_clone), null, Icons.Outlined.StopCircle, onClick = { vm.stop(c) })
                RowDivider()
                SettingRow(stringResource(R.string.clear_data), null, Icons.Outlined.CleaningServices, onClick = { confirmClear = true })
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) ConfirmDialog(
        title = stringResource(R.string.delete_confirm_title, c.displayName),
        body = stringResource(R.string.delete_confirm_body),
        confirm = stringResource(R.string.delete),
        onConfirm = { confirmDelete = false; vm.delete(c); onBack() },
        onDismiss = { confirmDelete = false },
    )
    if (confirmClear) ConfirmDialog(
        title = stringResource(R.string.clear_data),
        body = stringResource(R.string.clear_data_confirm),
        confirm = stringResource(R.string.clear_data),
        onConfirm = { confirmClear = false; vm.clearData(c) },
        onDismiss = { confirmClear = false },
    )
}

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body, color = Jomoj.colors.muted) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = Jomoj.colors.danger) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    )
}
