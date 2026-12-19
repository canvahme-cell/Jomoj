package com.jomoj.app.ui.vault

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CameraFront
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jomoj.app.R
import com.jomoj.app.data.NotificationMode
import com.jomoj.app.data.Settings
import com.jomoj.app.security.Biometrics
import com.jomoj.app.ui.JomojViewModel
import com.jomoj.app.ui.LocalAuthGate
import com.jomoj.app.ui.components.CloneIcon
import com.jomoj.app.ui.components.Pill
import com.jomoj.app.ui.components.RowDivider
import com.jomoj.app.ui.components.SectionLabel
import com.jomoj.app.ui.components.SettingRow
import com.jomoj.app.ui.components.SettingsGroup
import com.jomoj.app.ui.components.SwitchRow
import com.jomoj.app.ui.onboarding.PrimaryButton
import com.jomoj.app.ui.theme.Jomoj

@Composable
fun VaultScreen(vm: JomojViewModel, settings: Settings, onOpenDetail: (Long) -> Unit, onAddLockedApp: () -> Unit) {
    val unlocked by vm.unlocked.collectAsStateWithLifecycle()
    val gate = LocalAuthGate.current
    AnimatedContent(unlocked, label = "vault") { open ->
        if (!open) LockedVault { gate.require { } }
        else UnlockedVault(vm, settings, onOpenDetail, onAddLockedApp)
    }
}

@Composable
private fun Title() {
    Column(Modifier.padding(top = 24.dp, bottom = 8.dp)) {
        Text(stringResource(R.string.vault_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.vault_subtitle), style = MaterialTheme.typography.bodyMedium, color = Jomoj.colors.muted)
    }
}

@Composable
private fun LockedVault(onUnlock: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Title()
        Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(96.dp).clip(RoundedCornerShape(30.dp)).background(Jomoj.colors.hero), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Lock, null, tint = Color.White, modifier = Modifier.size(44.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.vault_locked_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.vault_locked_body), style = MaterialTheme.typography.bodyMedium, color = Jomoj.colors.muted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            Box(Modifier.width(220.dp)) { PrimaryButton(stringResource(R.string.unlock), onUnlock) }
        }
    }
}

@Composable
private fun UnlockedVault(vm: JomojViewModel, settings: Settings, onOpenDetail: (Long) -> Unit, onAddLockedApp: () -> Unit) {
    val clones by vm.clones.collectAsStateWithLifecycle()
    val vaultApps by vm.vaultApps.collectAsStateWithLifecycle()
    val instances = rememberAppInstances() ?: emptyMap()
    val entries = remember(vaultApps, instances) {
        vaultApps.sortedWith(compareBy({ (instances[it.key]?.label ?: it.pkg).lowercase() }, { it.userId }))
    }
    // Usage access is only needed to tell copies of the same app apart.
    val needsUsage = remember(entries, instances) {
        entries.any { e -> instances.values.count { it.pkg == e.pkg } > 1 }
    }
    val perms = rememberVaultPermissions()
    val hidden = clones.filter { it.inVault }
    val activity = LocalContext.current as FragmentActivity
    val bioAvailable = Biometrics.isAvailable(activity)
    LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Title() }
        item {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Jomoj.colors.pill), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Shield, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (settings.autoLockSeconds == 0) stringResource(R.string.vault_unlocked_now)
                            else stringResource(R.string.vault_unlocked, settings.autoLockSeconds),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(stringResource(R.string.vault_protected), style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted)
                    }
                    FilledIconButton(onClick = { vm.lockNow() }, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Outlined.Lock, stringResource(R.string.lock_now))
                    }
                }
            }
        }
        item { SectionLabel(stringResource(R.string.hidden_clones, hidden.size)) }
        if (hidden.isEmpty()) item {
            Text(stringResource(R.string.vault_empty), color = Jomoj.colors.muted, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
        }
        items(hidden, key = { it.id }) { c ->
            val label = vm.engine.appLabel(c.packageName)
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, onClick = { onOpenDetail(c.id) }) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CloneIcon(c.packageName, c.number, Color(c.badgeColor), size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.displayName, style = MaterialTheme.typography.titleSmall)
                        val mode = when {
                            c.muted -> stringResource(R.string.mute_clone)
                            c.notificationMode == NotificationMode.GENERIC -> stringResource(R.string.notif_generic)
                            c.notificationMode == NotificationMode.NONE -> stringResource(R.string.notif_none)
                            else -> stringResource(R.string.notif_full)
                        }
                        Text("$label #${c.number} · $mode", style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted, maxLines = 1)
                    }
                    OutlinedButton(onClick = { vm.launch(c) }, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.open)) }
                    IconButton(onClick = { onOpenDetail(c.id) }) { Icon(Icons.Outlined.MoreVert, null, tint = Jomoj.colors.muted) }
                }
            }
        }
        lockedAppsSection(vm, entries, instances, perms, needsUsage, onAddLockedApp)
        item { SectionLabel(stringResource(R.string.protection)) }
        item {
            SettingsGroup {
                if (bioAvailable) {
                    SwitchRow(stringResource(R.string.fingerprint_unlock), stringResource(R.string.fingerprint_unlock_sub),
                        Icons.Outlined.Fingerprint, settings.biometricEnabled) { vm.setBiometric(it) }
                    RowDivider()
                }
                SettingRow(stringResource(R.string.disguise_icon), stringResource(R.string.disguise_icon_sub), Icons.Outlined.Calculate) {
                    Pill(stringResource(R.string.later))
                }
                RowDivider()
                SettingRow(stringResource(R.string.intruder_selfie), stringResource(R.string.intruder_selfie_sub), Icons.Outlined.CameraFront) {
                    Pill(stringResource(R.string.later))
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
