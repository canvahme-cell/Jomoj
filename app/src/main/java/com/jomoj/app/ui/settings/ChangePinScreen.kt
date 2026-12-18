package com.jomoj.app.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.jomoj.app.R
import com.jomoj.app.ui.JomojViewModel
import com.jomoj.app.ui.lock.PinEntry

@Composable
fun ChangePinScreen(vm: JomojViewModel, onDone: () -> Unit) {
    var step by remember { mutableStateOf(0) }
    var newPin by remember { mutableStateOf("") }
    key(step) {
        when (step) {
            0 -> PinEntry(
                title = stringResource(R.string.change_pin_current), subtitle = stringResource(R.string.lock_body),
                biometricEnabled = false, verify = { vm.verifyPin(it) }, onFailure = { vm.registerFailure() },
                lockoutRemaining = { vm.lockoutRemaining() }, onSuccess = { step = 1 }, onCancel = onDone,
            )
            1 -> PinEntry(
                title = stringResource(R.string.change_pin_new), subtitle = stringResource(R.string.onb_pin_body),
                biometricEnabled = false, verify = { newPin = it; true }, onFailure = { 0 },
                lockoutRemaining = { 0 }, onSuccess = { step = 2 }, onCancel = onDone,
            )
            else -> PinEntry(
                title = stringResource(R.string.onb_pin_confirm_title), subtitle = stringResource(R.string.onb_pin_confirm_body),
                biometricEnabled = false, verify = { it == newPin }, onFailure = { 0 },
                lockoutRemaining = { 0 }, onSuccess = { vm.setPin(newPin) { vm.pinChanged() }; onDone() }, onCancel = onDone,
            )
        }
    }
}
