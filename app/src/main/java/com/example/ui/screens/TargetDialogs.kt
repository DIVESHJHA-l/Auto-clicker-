package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.ClickTarget
import com.example.model.SwipePath
import kotlin.math.roundToInt

@Composable
fun EditClickTargetDialog(
    target: ClickTarget,
    onDismiss: () -> Unit,
    onSave: (ClickTarget) -> Unit
) {
    var label by remember(target) { mutableStateOf(target.label) }
    var xText by remember(target) { mutableStateOf(target.x.roundToInt().toString()) }
    var yText by remember(target) { mutableStateOf(target.y.roundToInt().toString()) }
    var intervalText by remember(target) { mutableStateOf(target.intervalMs.toString()) }
    var durationText by remember(target) { mutableStateOf(target.clickDurationMs.toString()) }
    var enabled by remember(target) { mutableStateOf(target.enabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Click Target", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = xText,
                        onValueChange = { xText = it.filter(Char::isDigit) },
                        label = { Text("X (px)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = yText,
                        onValueChange = { yText = it.filter(Char::isDigit) },
                        label = { Text("Y (px)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = intervalText,
                    onValueChange = { intervalText = it.filter(Char::isDigit) },
                    label = { Text("Delay After Click (ms)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter(Char::isDigit) },
                    label = { Text("Hold Duration (ms)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Enabled in sequence", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    target.copy(
                        label = label.trim().ifBlank { target.label },
                        x = xText.toFloatOrNull()?.coerceAtLeast(0f) ?: target.x,
                        y = yText.toFloatOrNull()?.coerceAtLeast(0f) ?: target.y,
                        intervalMs = (intervalText.toLongOrNull() ?: target.intervalMs).coerceIn(10L, 3_600_000L),
                        clickDurationMs = (durationText.toLongOrNull() ?: target.clickDurationMs).coerceIn(10L, 10_000L),
                        enabled = enabled
                    )
                )
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun EditSwipePathDialog(
    path: SwipePath,
    onDismiss: () -> Unit,
    onSave: (SwipePath) -> Unit
) {
    var label by remember(path) { mutableStateOf(path.label) }
    var sx by remember(path) { mutableStateOf(path.startX.roundToInt().toString()) }
    var sy by remember(path) { mutableStateOf(path.startY.roundToInt().toString()) }
    var ex by remember(path) { mutableStateOf(path.endX.roundToInt().toString()) }
    var ey by remember(path) { mutableStateOf(path.endY.roundToInt().toString()) }
    var duration by remember(path) { mutableStateOf(path.durationMs.toString()) }
    var delayAfter by remember(path) { mutableStateOf(path.delayAfterMs.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Swipe Path", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sx,
                        onValueChange = { sx = it.filter(Char::isDigit) },
                        label = { Text("Start X") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sy,
                        onValueChange = { sy = it.filter(Char::isDigit) },
                        label = { Text("Start Y") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ex,
                        onValueChange = { ex = it.filter(Char::isDigit) },
                        label = { Text("End X") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ey,
                        onValueChange = { ey = it.filter(Char::isDigit) },
                        label = { Text("End Y") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it.filter(Char::isDigit) },
                    label = { Text("Swipe Duration (ms)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = delayAfter,
                    onValueChange = { delayAfter = it.filter(Char::isDigit) },
                    label = { Text("Repeat Interval After Swipe (ms)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    path.copy(
                        label = label.trim().ifBlank { path.label },
                        startX = sx.toFloatOrNull()?.coerceAtLeast(0f) ?: path.startX,
                        startY = sy.toFloatOrNull()?.coerceAtLeast(0f) ?: path.startY,
                        endX = ex.toFloatOrNull()?.coerceAtLeast(0f) ?: path.endX,
                        endY = ey.toFloatOrNull()?.coerceAtLeast(0f) ?: path.endY,
                        durationMs = (duration.toLongOrNull() ?: path.durationMs).coerceIn(50L, 10_000L),
                        delayAfterMs = (delayAfter.toLongOrNull() ?: path.delayAfterMs).coerceIn(50L, 3_600_000L)
                    )
                )
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
