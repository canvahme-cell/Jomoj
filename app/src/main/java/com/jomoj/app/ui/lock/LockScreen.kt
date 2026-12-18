package com.jomoj.app.ui.lock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.jomoj.app.R
import com.jomoj.app.security.Biometrics
import com.jomoj.app.ui.JomojViewModel
import com.jomoj.app.ui.components.PinDots
import com.jomoj.app.ui.components.PinPad
import com.jomoj.app.ui.theme.Jomoj
import kotlinx.coroutines.delay

const val PIN_LENGTH = 4

/** Full-screen PIN entry. [onCancel] null = cannot be dismissed (app lock). */
@Composable
fun LockScreen(
    vm: JomojViewModel,
    biometricEnabled: Boolean,
    onUnlocked: () -> Unit,
    onCancel: (() -> Unit)?,
) {
    PinEntry(
        title = stringResource(R.string.lock_title),
        subtitle = stringResource(R.string.lock_body),
        biometricEnabled = biometricEnabled,
        verify = { vm.verifyPin(it) },
        onFailure = { vm.registerFailure() },
        lockoutRemaining = { vm.lockoutRemaining() },
        onSuccess = { vm.unlock(); onUnlocked() },
        onBiometricSuccess = { vm.unlock(); onUnlocked() },
        onCancel = onCancel,
    )
}

@Composable
fun PinEntry(
    title: String,
    subtitle: String,
    biometricEnabled: Boolean,
    verify: (String) -> Boolean,
    onFailure: () -> Long,
    lockoutRemaining: () -> Long,
    onSuccess: () -> Unit,
    onBiometricSuccess: () -> Unit = onSuccess,
    onCancel: (() -> Unit)? = null,
) {
    val activity = LocalContext.current as FragmentActivity
    var pin by remember { mutableStateOf("") }
    var errorTick by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var waitMs by remember { mutableLongStateOf(lockoutRemaining()) }
    val wrong = stringResource(R.string.lock_wrong)
    val bioTitle = stringResource(R.string.bio_prompt_title)
    val usePin = stringResource(R.string.use_pin)
    val bioAvailable = biometricEnabled && Biometrics.isAvailable(activity)
    val askBio = { Biometrics.prompt(activity, bioTitle, usePin, onSuccess = onBiometricSuccess) }

    BackHandler(enabled = true) { onCancel?.invoke() ?: activity.moveTaskToBack(true) }
    LaunchedEffect(Unit) { if (bioAvailable) askBio() }
    LaunchedEffect(waitMs) {
        if (waitMs > 0) { delay(1000); waitMs = lockoutRemaining() }
    }
    LaunchedEffect(pin) {
        if (pin.length == PIN_LENGTH) {
            if (verify(pin)) onSuccess()
            else {
                errorTick++
                error = wrong
                waitMs = onFailure()
                delay(350)
                pin = ""
            }
        }
    }

    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .systemBarsPadding()
    ) {
        if (onCancel != null) {
            TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                Text(stringResource(R.string.cancel))
            }
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(56.dp))
            Box(Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(Jomoj.colors.pill), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            val waitText = if (waitMs > 0) stringResource(R.string.lock_wait, (waitMs / 1000 + 1).toInt()) else null
            Text(waitText ?: error ?: subtitle,
                color = if (error != null || waitText != null) MaterialTheme.colorScheme.error else Jomoj.colors.muted,
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            PinDots(PIN_LENGTH, pin.length, errorTick)
            Spacer(Modifier.weight(1f))
            PinPad(
                onDigit = { if (waitMs == 0L && pin.length < PIN_LENGTH) { pin += it; error = null } },
                onDelete = { pin = pin.dropLast(1) },
                onBiometric = if (bioAvailable) askBio else null,
            )
        }
    }
}

