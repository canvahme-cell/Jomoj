package com.jomoj.app.ui.vault

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jomoj.app.R
import com.jomoj.app.ui.JomojViewModel
import com.jomoj.app.ui.components.SectionLabel
import com.jomoj.app.ui.picker.AppList
import com.jomoj.app.ui.theme.Jomoj
import com.jomoj.app.vault.VaultPermissions

/** Vault section for real phone apps: setup state, the locked list and "Add app". */
fun LazyListScope.lockedAppsSection(
    vm: JomojViewModel,
    locked: List<String>,
    notifAccess: Boolean,
    appLock: Boolean,
    onAdd: () -> Unit,
) {
    item { SectionLabel(stringResource(R.string.locked_apps, locked.size)) }
    if (!notifAccess || !appLock) item { SetupCard(notifAccess, appLock) }
    if (locked.isEmpty()) item {
        Text(stringResource(R.string.locked_apps_empty), color = Jomoj.colors.muted, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
    }
    items(locked, key = { "locked:$it" }) { pkg -> LockedAppRow(vm, pkg) }
    item {
        OutlinedButton(onClick = onAdd, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Add, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.add_locked_app))
        }
    }
    if (locked.isNotEmpty()) item { Hint(stringResource(R.string.popup_tip)) }
    item { Hint(stringResource(R.string.icon_hint)) }
}

/** Re-reads the two permissions every time the screen resumes (the user returns from Settings). */
@Composable
fun rememberVaultPermissions(): Pair<Boolean, Boolean> {
    val ctx = LocalContext.current
    var notif by remember { mutableStateOf(VaultPermissions.hasNotificationAccess(ctx)) }
    var lock by remember { mutableStateOf(VaultPermissions.hasAppLock(ctx)) }
    LifecycleResumeEffect(Unit) {
        notif = VaultPermissions.hasNotificationAccess(ctx)
        lock = VaultPermissions.hasAppLock(ctx)
        onPauseOrDispose { }
    }
    return notif to lock
}

@Composable
private fun SetupCard(notifAccess: Boolean, appLock: Boolean) {
    val ctx = LocalContext.current
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.setup_needed), style = MaterialTheme.typography.titleSmall)
            PermissionRow(Icons.Outlined.Accessibility, stringResource(R.string.perm_lock), stringResource(R.string.perm_lock_sub), appLock) {
                VaultPermissions.openAppLock(ctx)
            }
            PermissionRow(Icons.Outlined.NotificationsOff, stringResource(R.string.perm_notif), stringResource(R.string.perm_notif_sub), notifAccess) {
                VaultPermissions.openNotificationAccess(ctx)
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

@Composable
private fun LockedAppRow(vm: JomojViewModel, pkg: String) {
    val ctx = LocalContext.current
    val label = remember(pkg) { vm.engine.appLabel(pkg) }
    val icon: ImageBitmap? = remember(pkg) { vm.engine.appIcon(pkg)?.toBitmap(120, 120)?.asImageBitmap() }
    var menu by remember { mutableStateOf(false) }
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Image(icon, null, Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)))
            else Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(Jomoj.colors.pill))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.locked_app_sub), style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted, maxLines = 1)
            }
            OutlinedButton(onClick = { vm.openLockedApp(pkg) }, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.open)) }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, null, tint = Jomoj.colors.muted) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.notif_settings)) },
                        onClick = { menu = false; VaultPermissions.openAppNotificationSettings(ctx, pkg) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.remove_lock)) },
                        onClick = { menu = false; vm.removeLockedApp(pkg) })
                }
            }
        }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockedAppPickerScreen(vm: JomojViewModel, onBack: () -> Unit) {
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
        AppList(vm, Modifier.padding(padding)) { app ->
            vm.addLockedApp(app)
            onBack()
        }
    }
}
