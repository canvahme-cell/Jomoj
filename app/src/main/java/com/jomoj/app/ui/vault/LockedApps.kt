package com.jomoj.app.ui.vault

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jomoj.app.R
import com.jomoj.app.data.Clone
import com.jomoj.app.data.RELOCK_DEFAULT
import com.jomoj.app.data.RELOCK_SCREEN_OFF
import com.jomoj.app.data.RelockChoices
import com.jomoj.app.data.VaultApp
import com.jomoj.app.data.VaultNotif
import com.jomoj.app.ui.JomojViewModel
import com.jomoj.app.ui.components.ChoiceCard
import com.jomoj.app.ui.components.CloneIcon
import com.jomoj.app.ui.components.Pill
import com.jomoj.app.ui.components.RowDivider
import com.jomoj.app.ui.components.SectionLabel
import com.jomoj.app.ui.components.SettingsGroup
import com.jomoj.app.ui.components.SwitchRow
import com.jomoj.app.ui.theme.Jomoj
import com.jomoj.app.vault.AppInstance
import com.jomoj.app.vault.PhoneApps
import com.jomoj.app.vault.VaultPermissions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Permissions the phone-app part of the Vault depends on. */
data class VaultPerms(val notif: Boolean, val lock: Boolean, val usage: Boolean)

/** Every launchable app copy on the phone, keyed like [VaultApp.key]; null while loading. */
@Composable
fun rememberAppInstances(): Map<String, AppInstance>? {
    val ctx = LocalContext.current
    val value by produceState<Map<String, AppInstance>?>(null) {
        value = withContext(Dispatchers.IO) {
            PhoneApps.instances(ctx).associateBy { VaultApp.keyOf(it.pkg, it.userId) }
        }
    }
    return value
}

/** Vault section for phone apps: setup state, the list (one row per app copy) and "Add app". */
fun LazyListScope.lockedAppsSection(
    vm: JomojViewModel,
    entries: List<VaultApp>,
    instances: Map<String, AppInstance>,
    perms: VaultPerms,
    needsUsage: Boolean,
    onAdd: () -> Unit,
) {
    item { SectionLabel(stringResource(R.string.locked_apps, entries.size)) }
    if (!perms.notif || !perms.lock || (needsUsage && !perms.usage)) item { SetupCard(perms, needsUsage) }
    if (entries.isEmpty()) item {
        Text(stringResource(R.string.locked_apps_empty), color = Jomoj.colors.muted, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
    }
    items(entries, key = { it.key }) { e -> VaultAppRow(vm, e, instances[e.key]) }
    item {
        OutlinedButton(onClick = onAdd, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Add, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.add_locked_app))
        }
    }
    if (entries.isNotEmpty()) item { Hint(stringResource(R.string.popup_tip)) }
}

/** Re-reads the permissions every time the screen resumes (the user returns from Settings). */
@Composable
fun rememberVaultPermissions(): VaultPerms {
    val ctx = LocalContext.current
    fun read() = VaultPerms(
        VaultPermissions.hasNotificationAccess(ctx), VaultPermissions.hasAppLock(ctx), PhoneApps.hasUsageAccess(ctx),
    )
    var perms by remember { mutableStateOf(read()) }
    LifecycleResumeEffect(Unit) {
        perms = read()
        onPauseOrDispose { }
    }
    return perms
}

@Composable
private fun SetupCard(perms: VaultPerms, needsUsage: Boolean) {
    val ctx = LocalContext.current
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.setup_needed), style = MaterialTheme.typography.titleSmall)
            PermissionRow(Icons.Outlined.Accessibility, stringResource(R.string.perm_lock), stringResource(R.string.perm_lock_sub), perms.lock) {
                VaultPermissions.openAppLock(ctx)
            }
            PermissionRow(Icons.Outlined.NotificationsOff, stringResource(R.string.perm_notif), stringResource(R.string.perm_notif_sub), perms.notif) {
                VaultPermissions.openNotificationAccess(ctx)
            }
            if (needsUsage) PermissionRow(Icons.Outlined.QueryStats, stringResource(R.string.perm_usage), stringResource(R.string.perm_usage_sub), perms.usage) {
                VaultPermissions.openUsageAccess(ctx)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.restricted_hint), style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = { VaultPermissions.openJomojAppInfo(ctx) }) { Text(stringResource(R.string.open_app_info)) }
            }
        }
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, subtitle: String, granted: Boolean, onTurnOn: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Jomoj.colors.pill), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted)
        }
        Spacer(Modifier.width(8.dp))
        if (granted) {
            Icon(Icons.Outlined.CheckCircle, stringResource(R.string.perm_on), tint = MaterialTheme.colorScheme.primary)
        } else {
            FilledTonalButton(onClick = onTurnOn, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.turn_on)) }
        }
    }
}

// --- labels ---

@Composable
private fun instanceLabel(inst: AppInstance?, fallback: String): String {
    val base = inst?.label ?: fallback
    return if (inst?.isSecondCopy == true) stringResource(R.string.vault_second_copy, base) else base
}

@Composable
fun relockLabel(s: Int): String = when {
    s == RELOCK_DEFAULT -> stringResource(R.string.relock_default)
    s == RELOCK_SCREEN_OFF -> stringResource(R.string.relock_screen_off)
    s == 0 -> stringResource(R.string.relock_every_time)
    s < 60 -> stringResource(R.string.relock_seconds, s)
    s < 3600 -> stringResource(R.string.relock_minutes, s / 60)
    else -> stringResource(R.string.relock_hours, s / 3600)
}

@Composable
private fun notifLabel(n: VaultNotif) = when (n) {
    VaultNotif.MASKED -> stringResource(R.string.vnotif_masked_short)
    VaultNotif.NORMAL -> stringResource(R.string.vnotif_normal_short)
    VaultNotif.NONE -> stringResource(R.string.vnotif_none_short)
}

@Composable
private fun summary(e: VaultApp): String = listOfNotNull(
    if (e.lock) stringResource(R.string.vault_locked_short) else stringResource(R.string.vault_not_locked_short),
    if (e.hide) stringResource(R.string.vault_hidden_short) else null,
    notifLabel(e.notif),
    if (e.lock) relockLabel(e.relockSeconds) else null,
).joinToString(" · ")

@Composable
private fun AppIconBox(icon: ImageBitmap?, size: Int = 44) {
    if (icon != null) Image(icon, null, Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.3).dp)))
    else Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.3).dp)).background(Jomoj.colors.pill))
}

// --- Vault list row + its settings sheet ---

@Composable
private fun VaultAppRow(vm: JomojViewModel, e: VaultApp, inst: AppInstance?) {
    val label = instanceLabel(inst, e.pkg)
    val icon: ImageBitmap? = remember(e.key, inst) { inst?.icon?.toBitmap(120, 120)?.asImageBitmap() }
    var sheet by remember { mutableStateOf(false) }
    Surface(onClick = { sheet = true }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIconBox(icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (inst == null) stringResource(R.string.vault_app_missing) else summary(e),
                    style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted, maxLines = 2)
            }
            if (inst != null) {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { vm.openVaultApp(e) }, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.open)) }
            }
        }
    }
    if (sheet) VaultAppSheet(vm, e, label, icon, onDismiss = { sheet = false })
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun VaultAppSheet(vm: JomojViewModel, initial: VaultApp, label: String, icon: ImageBitmap?, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val live by vm.vaultApps.collectAsStateWithLifecycle()
    val e = live.firstOrNull { it.key == initial.key } ?: initial
    var hideHelp by remember { mutableStateOf(false) }
    fun save(v: VaultApp) = vm.putVaultApp(v)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconBox(icon, 52)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(e.pkg, style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted, maxLines = 1)
                }
            }

            SectionLabel(stringResource(R.string.protection))
            SettingsGroup {
                SwitchRow(stringResource(R.string.vault_lock), stringResource(R.string.vault_lock_sub), Icons.Outlined.Lock, e.lock) {
                    save(e.copy(lock = it))
                }
                RowDivider()
                SwitchRow(stringResource(R.string.vault_hide), stringResource(R.string.vault_hide_sub), Icons.Outlined.VisibilityOff, e.hide) {
                    save(e.copy(hide = it)); if (it) hideHelp = true
                }
            }

            if (e.lock) {
                SectionLabel(stringResource(R.string.relock_title))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RelockChoices.forEach { s ->
                        FilterChip(selected = e.relockSeconds == s, onClick = { save(e.copy(relockSeconds = s)) },
                            label = { Text(relockLabel(s)) })
                    }
                }
            }

            SectionLabel(stringResource(R.string.vnotif_title))
            NotifChoices(e.notif) { save(e.copy(notif = it)) }
            Spacer(Modifier.height(12.dp))
            SettingsGroup {
                SwitchRow(stringResource(R.string.vnotif_unlocked), stringResource(R.string.vnotif_unlocked_sub), Icons.Outlined.Notifications,
                    e.normalWhileUnlocked) { save(e.copy(normalWhileUnlocked = it)) }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { VaultPermissions.openAppNotificationSettings(ctx, e.pkg) }, modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.notif_settings), maxLines = 1) }
                Button(onClick = { onDismiss(); vm.openVaultApp(e) }, modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.open)) }
            }
            TextButton(onClick = { onDismiss(); vm.removeVaultApp(e, label) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.remove_from_vault), color = Jomoj.colors.danger)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    if (hideHelp) HideHelpDialog(label) { hideHelp = false }
}

@Composable
private fun NotifChoices(selected: VaultNotif, onSelect: (VaultNotif) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoiceCard(stringResource(R.string.vnotif_masked), stringResource(R.string.vnotif_masked_sub), selected == VaultNotif.MASKED) { onSelect(VaultNotif.MASKED) }
        ChoiceCard(stringResource(R.string.vnotif_normal), stringResource(R.string.vnotif_normal_sub), selected == VaultNotif.NORMAL) { onSelect(VaultNotif.NORMAL) }
        ChoiceCard(stringResource(R.string.vnotif_none), stringResource(R.string.vnotif_none_sub), selected == VaultNotif.NONE) { onSelect(VaultNotif.NONE) }
    }
}

/** Android lets only the phone itself hide another app's icon: explain and open the phone's setting. */
@Composable
private fun HideHelpDialog(label: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.hide_help_title, label)) },
        text = { Text(stringResource(R.string.hide_help_body, label), color = Jomoj.colors.muted) },
        confirmButton = { TextButton(onClick = { onDismiss(); VaultPermissions.openHideAppsSettings(ctx) }) { Text(stringResource(R.string.open_phone_settings)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.later)) } },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    )
}

// --- picker: every app copy on the phone + Jomoj clones ---

private sealed interface PickTarget {
    data class Phone(val inst: AppInstance) : PickTarget
    data class JomojClone(val clone: Clone, val label: String) : PickTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockedAppPickerScreen(vm: JomojViewModel, onBack: () -> Unit) {
    val instances = rememberAppInstances()
    val inVault by vm.vaultApps.collectAsStateWithLifecycle()
    val clones by vm.clones.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var target by remember { mutableStateOf<PickTarget?>(null) }
    val vaultKeys = remember(inVault) { inVault.map { it.key }.toSet() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.pick_locked_app), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.pick_locked_app_body), style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search_apps)) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedBorderColor = Jomoj.colors.line,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            )
            val list = instances?.values?.toList()
            if (list == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Column
            }
            val q = query.trim()
            val phone = list.filter { q.isBlank() || it.label.contains(q, true) || it.pkg.contains(q, true) }
            val cloneItems = clones.map { it to "${vm.engine.appLabel(it.packageName)} · ${it.displayName}" }
                .filter { (_, l) -> q.isBlank() || l.contains(q, true) }
            LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (cloneItems.isNotEmpty()) {
                    item { SectionLabel(stringResource(R.string.pick_section_clones)) }
                    items(cloneItems, key = { "c:${it.first.id}" }) { (clone, label) ->
                        val added = clone.locked || clone.inVault
                        PickRow(
                            icon = { CloneIcon(clone.packageName, clone.number, Color(clone.badgeColor), size = 44.dp) },
                            label = label, tag = null, added = added,
                        ) { target = PickTarget.JomojClone(clone, label) }
                    }
                }
                item { SectionLabel(stringResource(R.string.pick_section_phone)) }
                items(phone, key = { "p:${it.pkg}:${it.userId}" }) { inst ->
                    val icon = remember(inst) { inst.icon.toBitmap(120, 120).asImageBitmap() }
                    PickRow(
                        icon = { AppIconBox(icon) },
                        label = inst.label,
                        tag = if (inst.isSecondCopy) stringResource(R.string.second_copy_tag) else null,
                        added = VaultApp.keyOf(inst.pkg, inst.userId) in vaultKeys,
                    ) { target = PickTarget.Phone(inst) }
                }
            }
        }
    }

    when (val t = target) {
        is PickTarget.Phone -> {
            val label = instanceLabel(t.inst, t.inst.pkg)
            val icon = remember(t) { t.inst.icon.toBitmap(120, 120).asImageBitmap() }
            AddToVaultSheet(label, { AppIconBox(icon, 52) }, isClone = false, onDismiss = { target = null }) { hide, notif ->
                vm.addVaultApp(VaultApp(pkg = t.inst.pkg, userId = t.inst.userId, lock = true, hide = hide, notif = notif), label)
                target = null
                onBack()
            }
        }
        is PickTarget.JomojClone -> AddToVaultSheet(
            t.label, { CloneIcon(t.clone.packageName, t.clone.number, Color(t.clone.badgeColor), size = 52.dp) },
            isClone = true, onDismiss = { target = null },
        ) { hide, notif ->
            vm.addCloneToVault(t.clone, hide, notif)
            target = null
            onBack()
        }
        null -> Unit
    }
}

@Composable
private fun PickRow(icon: @Composable () -> Unit, label: String, tag: String?, added: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            icon()
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (tag != null) {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Outlined.ContentCopy, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(tag, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.weight(1f))
            if (added) Pill(stringResource(R.string.in_vault))
        }
    }
}

/** Asked when adding: lock only, or lock and hide; and how notifications look while locked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToVaultSheet(
    label: String,
    icon: @Composable () -> Unit,
    isClone: Boolean,
    onDismiss: () -> Unit,
    onAdd: (hide: Boolean, notif: VaultNotif) -> Unit,
) {
    var hide by remember { mutableStateOf(false) }
    var notif by remember { mutableStateOf(VaultNotif.MASKED) }
    var hideHelp by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon()
                Spacer(Modifier.width(14.dp))
                Text(stringResource(R.string.add_to_vault_title, label), style = MaterialTheme.typography.titleLarge)
            }
            SectionLabel(stringResource(R.string.add_mode_title))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceCard(stringResource(R.string.add_mode_lock), stringResource(R.string.add_mode_lock_sub), !hide) { hide = false }
                ChoiceCard(
                    stringResource(R.string.add_mode_lock_hide),
                    stringResource(if (isClone) R.string.add_mode_lock_hide_clone_sub else R.string.add_mode_lock_hide_sub),
                    hide,
                ) { hide = true }
            }
            SectionLabel(stringResource(R.string.vnotif_title))
            NotifChoices(notif) { notif = it }
            Spacer(Modifier.height(8.dp))
            Hint(stringResource(R.string.add_more_settings_hint))
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { if (hide && !isClone) hideHelp = true else onAdd(hide, notif) },
                modifier = Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.medium,
            ) { Text(stringResource(R.string.add_to_vault)) }
            Spacer(Modifier.height(16.dp))
        }
    }
    if (hideHelp) {
        val ctx = LocalContext.current
        AlertDialog(
            onDismissRequest = { hideHelp = false; onAdd(true, notif) },
            title = { Text(stringResource(R.string.hide_help_title, label)) },
            text = { Text(stringResource(R.string.hide_help_body, label), color = Jomoj.colors.muted) },
            confirmButton = {
                TextButton(onClick = { hideHelp = false; onAdd(true, notif); VaultPermissions.openHideAppsSettings(ctx) }) {
                    Text(stringResource(R.string.open_phone_settings))
                }
            },
            dismissButton = { TextButton(onClick = { hideHelp = false; onAdd(true, notif) }) { Text(stringResource(R.string.later)) } },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
}

@Composable
private fun Hint(text: String) {
    Row(Modifier.padding(horizontal = 4.dp)) {
        Icon(Icons.Outlined.Info, null, tint = Jomoj.colors.muted, modifier = Modifier.size(16.dp).padding(top = 2.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted)
    }
}
