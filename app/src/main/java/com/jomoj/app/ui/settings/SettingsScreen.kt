package com.jomoj.app.ui.settings

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.PhonelinkLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import com.jomoj.app.BuildConfig
import com.jomoj.app.R
import com.jomoj.app.data.Palette
import com.jomoj.app.data.Settings
import com.jomoj.app.security.Biometrics
import com.jomoj.app.ui.JomojViewModel
import com.jomoj.app.ui.LocalAuthGate
import com.jomoj.app.ui.components.RowDivider
import com.jomoj.app.ui.components.SectionLabel
import com.jomoj.app.ui.components.SettingRow
import com.jomoj.app.ui.components.SettingsGroup
import com.jomoj.app.ui.components.SwitchRow
import com.jomoj.app.ui.theme.Jomoj
import java.io.File

private val AutoLockOptions = listOf(0, 30, 60, 300)

@Composable
fun SettingsScreen(vm: JomojViewModel, settings: Settings, onChangePin: () -> Unit, onLanguageChanged: () -> Unit) {
    val context = LocalContext.current
    val activity = context as FragmentActivity
    val gate = LocalAuthGate.current
    var dialog by remember { mutableStateOf<String?>(null) }
    val bioAvailable = Biometrics.isAvailable(activity)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 24.dp))

        SectionLabel(stringResource(R.string.appearance))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PaletteCard(Modifier.weight(1f), stringResource(R.string.palette_nebula), listOf(0xFF0B0D17, 0xFF7C6CFF, 0xFF4F8BFF), settings.palette == Palette.NEBULA) { vm.setPalette(Palette.NEBULA) }
            PaletteCard(Modifier.weight(1f), stringResource(R.string.palette_amethyst), listOf(0xFF0E0B14, 0xFFA78BFA, 0xFFF472B6), settings.palette == Palette.AMETHYST) { vm.setPalette(Palette.AMETHYST) }
            PaletteCard(Modifier.weight(1f), stringResource(R.string.palette_azure), listOf(0xFF0A0F1A, 0xFF3B82F6, 0xFF8B5CF6), settings.palette == Palette.AZURE) { vm.setPalette(Palette.AZURE) }
        }
        Spacer(Modifier.height(10.dp))
        SettingsGroup {
            SettingRow(stringResource(R.string.language), languageLabel(settings.language), Icons.Outlined.Language, onClick = { dialog = "lang" })
        }

        SectionLabel(stringResource(R.string.security))
        SettingsGroup {
            if (bioAvailable) {
                SwitchRow(stringResource(R.string.fingerprint_unlock), stringResource(R.string.fingerprint_unlock_sub), Icons.Outlined.Fingerprint, settings.biometricEnabled) { v ->
                    gate.require { vm.setBiometric(v) }
                }
                RowDivider()
            }
            SettingRow(stringResource(R.string.change_pin), null, Icons.Outlined.Password, onClick = onChangePin)
            RowDivider()
            SwitchRow(stringResource(R.string.lock_app), stringResource(R.string.lock_app_sub), Icons.Outlined.PhonelinkLock, settings.lockAppOnOpen) { v ->
                gate.require { vm.setLockAppOnOpen(v) }
            }
            RowDivider()
            SettingRow(stringResource(R.string.auto_lock), autoLockLabel(settings.autoLockSeconds), Icons.Outlined.LockClock, onClick = { dialog = "autolock" })
        }

        SectionLabel(stringResource(R.string.background))
        SettingsGroup {
            val ignoring = remember(dialog) { isIgnoringBattery(context) }
            SettingRow(stringResource(R.string.battery_opt),
                if (ignoring) stringResource(R.string.battery_opt_done) else stringResource(R.string.battery_opt_sub),
                Icons.Outlined.BatteryChargingFull, onClick = { requestIgnoreBattery(context) })
        }

        SectionLabel(stringResource(R.string.about))
        SettingsGroup {
            SettingRow(stringResource(R.string.version), BuildConfig.VERSION_NAME, Icons.Outlined.Info)
            RowDivider()
            SettingRow(stringResource(R.string.licenses), null, Icons.Outlined.Description, onClick = { dialog = "licenses" })
            RowDivider()
            SettingRow(stringResource(R.string.share_logs), stringResource(R.string.share_logs_sub), Icons.Outlined.BugReport, onClick = {
                if (!shareLogs(context)) vm.message(context.getString(R.string.no_logs))
            })
        }
        Text(stringResource(R.string.disclaimer), style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted,
            modifier = Modifier.padding(vertical = 20.dp, horizontal = 4.dp))
    }

    when (dialog) {
        "lang" -> ChoiceDialog(
            title = stringResource(R.string.language),
            options = listOf("system" to stringResource(R.string.lang_system), "en" to stringResource(R.string.lang_en), "bn" to stringResource(R.string.lang_bn)),
            selected = settings.language,
            onSelect = { lang -> dialog = null; if (lang != settings.language) { vm.setLanguage(lang); onLanguageChanged() } },
            onDismiss = { dialog = null },
        )
        "autolock" -> ChoiceDialog(
            title = stringResource(R.string.auto_lock),
            options = AutoLockOptions.map { it to autoLockLabel(it) },
            selected = settings.autoLockSeconds,
            onSelect = { dialog = null; vm.setAutoLock(it) },
            onDismiss = { dialog = null },
        )
        "licenses" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.licenses)) },
            text = { Text(stringResource(R.string.licenses_body), color = Jomoj.colors.muted) },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.ok)) } },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
}

@Composable
private fun languageLabel(code: String) = when (code) {
    "en" -> stringResource(R.string.lang_en)
    "bn" -> stringResource(R.string.lang_bn)
    else -> stringResource(R.string.lang_system)
}

@Composable
private fun autoLockLabel(s: Int) = when {
    s == 0 -> stringResource(R.string.auto_lock_immediately)
    s < 60 -> stringResource(R.string.auto_lock_seconds, s)
    else -> stringResource(R.string.auto_lock_minutes, s / 60)
}

@Composable
private fun PaletteCard(modifier: Modifier, name: String, colors: List<Long>, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Jomoj.colors.line),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                colors.forEach { c ->
                    Box(Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainer).padding(2.dp).clip(CircleShape).background(Color(c)))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(name, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun <T> ChoiceDialog(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = value == selected, onClick = { onSelect(value) })
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    )
}

private fun isIgnoringBattery(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

@SuppressLint("BatteryLife")
private fun requestIgnoreBattery(context: Context) {
    val intent = if (!isIgnoringBattery(context))
        Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
    else Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    runCatching { context.startActivity(intent) }
}

private fun shareLogs(context: Context): Boolean {
    val dir = File(context.filesDir, "logs")
    val logs = dir.listFiles()?.filter { it.length() > 0 }?.sortedBy { it.name }.orEmpty()
    if (logs.isEmpty()) return false
    val out = File(context.cacheDir, "shared/jomoj-logs.txt").apply { parentFile?.mkdirs() }
    out.writeText("Jomoj ${BuildConfig.VERSION_NAME} · Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT}) · ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n\n")
    logs.forEach { out.appendText(it.readText().takeLast(1_500_000)) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.logs", out)
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, null))
    return true
}
