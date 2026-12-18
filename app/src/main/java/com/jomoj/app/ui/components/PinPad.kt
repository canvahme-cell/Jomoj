package com.jomoj.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jomoj.app.ui.theme.Jomoj
import kotlin.math.roundToInt

/** Row of PIN dots; shakes when [errorTick] changes. */
@Composable
fun PinDots(length: Int, filled: Int, errorTick: Int) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(errorTick) {
        if (errorTick > 0) {
            for (x in listOf(18f, -14f, 10f, -6f, 0f)) shake.animateTo(x, tween(55))
        }
    }
    Row(
        Modifier.offset { IntOffset(shake.value.roundToInt(), 0) },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        repeat(length) { i ->
            val on = i < filled
            Box(
                Modifier.size(16.dp).clip(CircleShape)
                    .then(
                        if (on) Modifier.background(if (errorTick > 0 && filled == length) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        else Modifier.border(2.dp, Jomoj.colors.muted.copy(alpha = 0.6f), CircleShape)
                    )
            )
        }
    }
}

@Composable
fun PinPad(
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    onBiometric: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "bio", "0", "del")
    Column(modifier.widthIn(max = 360.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        keys.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { k ->
                    val mod = Modifier.weight(1f).height(64.dp)
                    when (k) {
                        "bio" -> if (onBiometric != null) KeyButton(mod, transparent = true, onClick = onBiometric) {
                            Icon(Icons.Outlined.Fingerprint, "Fingerprint", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                        } else Box(mod)
                        "del" -> KeyButton(mod, transparent = true, onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onDelete()
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.Backspace, "Delete", tint = Jomoj.colors.muted)
                        }
                        else -> KeyButton(mod, onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onDigit(k[0])
                        }) {
                            Text(k, fontSize = 24.sp, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyButton(modifier: Modifier, transparent: Boolean = false, onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = if (transparent) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
    ) { Box(contentAlignment = Alignment.Center) { content() } }
}

