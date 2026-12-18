package com.jomoj.app.ui.onboarding

import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.jomoj.app.R
import com.jomoj.app.data.SettingsStore
import com.jomoj.app.security.Biometrics
import com.jomoj.app.ui.JomojViewModel
import com.jomoj.app.ui.lock.PIN_LENGTH
import com.jomoj.app.ui.components.PinDots
import com.jomoj.app.ui.components.PinPad
import com.jomoj.app.ui.picker.AppList
import com.jomoj.app.ui.picker.CloningDialog
import com.jomoj.app.ui.theme.Jomoj
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect

private enum class Step { WELCOME, PIN, CONFIRM, BIOMETRIC, FIRST_CLONE }

@Composable
fun OnboardingFlow(vm: JomojViewModel) {
    var step by rememberSaveable { mutableStateOf(Step.WELCOME) }
    var firstPin by rememberSaveable { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding()) {
        AnimatedContent(step, label = "onb", transitionSpec = {
            (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
        }) { s ->
            when (s) {
                Step.WELCOME -> Welcome { step = Step.PIN }
                Step.PIN -> PinStep(1, stringResource(R.string.onb_pin_title), stringResource(R.string.onb_pin_body), null) {
                    firstPin = it; step = Step.CONFIRM
                }
                Step.CONFIRM -> PinStep(1, stringResource(R.string.onb_pin_confirm_title), stringResource(R.string.onb_pin_confirm_body), firstPin,
                    onMismatch = { firstPin = ""; step = Step.PIN }) {
                    vm.setPin(it); step = Step.BIOMETRIC
                }
                Step.BIOMETRIC -> BiometricStep(vm) { step = Step.FIRST_CLONE }
                Step.FIRST_CLONE -> FirstClone(vm) { vm.finishOnboarding() }
            }
        }
    }
    CloningDialog(vm)
}

@Composable
private fun StepHeader(index: Int) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { i ->
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (i < index) MaterialTheme.colorScheme.primary else Jomoj.colors.line))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.step_of, index, 3), style = MaterialTheme.typography.labelMedium, color = Jomoj.colors.muted)
    }
}

@Composable
private fun HeroIcon(icon: ImageVector, gradient: Boolean = false) {
    Box(
        Modifier.size(if (gradient) 96.dp else 72.dp).clip(RoundedCornerShape(if (gradient) 30.dp else 24.dp))
            .then(if (gradient) Modifier.background(Jomoj.colors.hero) else Modifier.background(Jomoj.colors.pill)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (gradient) Color.White else MaterialTheme.colorScheme.primary, modifier = Modifier.size(if (gradient) 48.dp else 34.dp))
    }
}

@Composable
private fun Welcome(onNext: () -> Unit) {
    val activity = LocalContext.current as Activity
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        HeroIcon(Icons.Outlined.Layers, gradient = true)
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.onb_welcome_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.onb_welcome_body), style = MaterialTheme.typography.bodyLarge, color = Jomoj.colors.muted, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1.2f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("en" to "English", "bn" to "বাংলা").forEach { (code, label) ->
                TextButton(onClick = { SettingsStore.setLanguageSync(activity, code); activity.recreate() }) { Text(label) }
            }
        }
        Spacer(Modifier.height(8.dp))
        PrimaryButton(stringResource(R.string.onb_get_started), onNext)
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
    ) { Text(text, style = MaterialTheme.typography.titleSmall) }
}

@Composable
private fun PinStep(index: Int, title: String, body: String, mustMatch: String?, onMismatch: () -> Unit = {}, onDone: (String) -> Unit) {
    var pin by rememberSaveable { mutableStateOf("") }
    var errorTick by rememberSaveable { mutableIntStateOf(0) }
    var mismatch by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(pin) {
        if (pin.length == PIN_LENGTH) {
            delay(150)
            if (mustMatch != null && pin != mustMatch) {
                errorTick++; mismatch = true; delay(700); pin = ""; onMismatch()
            } else onDone(pin)
        }
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        StepHeader(index)
        Spacer(Modifier.height(16.dp))
        HeroIcon(Icons.Outlined.Lock)
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(if (mismatch) stringResource(R.string.onb_pin_mismatch) else body,
            color = if (mismatch) MaterialTheme.colorScheme.error else Jomoj.colors.muted,
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
        Spacer(Modifier.height(28.dp))
        PinDots(PIN_LENGTH, pin.length, errorTick)
        Spacer(Modifier.weight(1f))
        PinPad(onDigit = { if (pin.length < PIN_LENGTH) pin += it }, onDelete = { pin = pin.dropLast(1) },
            modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BiometricStep(vm: JomojViewModel, onNext: () -> Unit) {
    val activity = LocalContext.current as FragmentActivity
    val available = Biometrics.isAvailable(activity)
    val title = stringResource(R.string.bio_prompt_title)
    val cancel = stringResource(R.string.cancel)
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        StepHeader(2)
        Column(Modifier.weight(1f).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            HeroIcon(Icons.Outlined.Fingerprint, gradient = true)
            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.onb_bio_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(if (available) R.string.onb_bio_body else R.string.onb_bio_unavailable),
                style = MaterialTheme.typography.bodyLarge, color = Jomoj.colors.muted, textAlign = TextAlign.Center)
        }
        Column(Modifier.padding(24.dp)) {
            if (available) {
                PrimaryButton(stringResource(R.string.onb_bio_enable), {
                    Biometrics.prompt(activity, title, cancel, onSuccess = { vm.setBiometric(true); onNext() })
                })
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.onb_skip)) }
            } else PrimaryButton(stringResource(R.string.continue_), onNext)
        }
    }
}

@Composable
private fun FirstClone(vm: JomojViewModel, onDone: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        StepHeader(3)
        AppList(vm, Modifier.weight(1f), header = {
            Column(Modifier.padding(bottom = 8.dp)) {
                Text(stringResource(R.string.onb_first_title), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.onb_first_body), color = Jomoj.colors.muted, style = MaterialTheme.typography.bodyMedium)
            }
        }) { app -> vm.createClone(app) { if (it != null) onDone() } }
        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text(stringResource(R.string.onb_skip)) }
    }
}
