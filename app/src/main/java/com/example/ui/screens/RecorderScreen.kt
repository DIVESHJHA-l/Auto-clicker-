package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.GestureRecorder
import com.example.model.GesturePoint
import com.example.model.GestureStroke
import com.example.model.RecordedGesture
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.LabeledSliderRow
import com.example.ui.components.NumericStepperRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.TextInputDialog
import com.example.ui.components.formatDuration
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MonoReadoutStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun RecorderScreen(
    recordings: List<RecordedGesture>,
    onRecordOverApps: () -> Unit,
    onSavePracticeRecording: (String, List<GestureStroke>, Int, Int) -> Unit,
    onPlayGesture: (RecordedGesture) -> Unit,
    onRenameGesture: (String, String) -> Unit,
    onUpdatePlayback: (String, Boolean, Int, Float, Long) -> Unit,
    onDeleteGesture: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = AppTheme.colors
    var showPracticePad by remember { mutableStateOf(false) }
    var renamingGesture by remember { mutableStateOf<RecordedGesture?>(null) }
    var deletingGesture by remember { mutableStateOf<RecordedGesture?>(null) }
    var tuningGesture by remember { mutableStateOf<RecordedGesture?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Gesture Recorder", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Capture taps and custom swipe paths, then replay them via Accessibility gestures.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GradientButton(
                    text = "Record Over Other Apps",
                    icon = Icons.Rounded.FiberManualRecord,
                    testTag = "recorder_overlay_button",
                    colors = listOf(ext.statusError, ext.neonViolet, ext.gradientMid),
                    onClick = onRecordOverApps
                )
                OutlinedButton(
                    onClick = { showPracticePad = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("recorder_pad_button")
                ) {
                    Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Record on In-App Canvas")
                }
            }
        }

        // Honest Android platform disclosure
        item {
            GlassCard(accentBorder = true) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = ext.neonCyan, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(stringResource(R.string.recorder_notice_title), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.recorder_notice_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.subtleText
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Saved Recordings (${recordings.size})")
        }

        if (recordings.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Gesture,
                    title = "No saved gestures yet",
                    subtitle = "Tap Record Over Other Apps to trace real taps and swipes directly over any app, or try the in-app canvas."
                )
            }
        } else {
            items(recordings, key = { it.id }) { gesture ->
                GestureCard(
                    gesture = gesture,
                    onPlay = { onPlayGesture(gesture) },
                    onTune = { tuningGesture = gesture },
                    onRename = { renamingGesture = gesture },
                    onDelete = { deletingGesture = gesture }
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showPracticePad) {
        PracticeRecorderDialog(
            onDismiss = { showPracticePad = false },
            onSave = { name, strokes, w, h ->
                onSavePracticeRecording(name, strokes, w, h)
                showPracticePad = false
            }
        )
    }

    renamingGesture?.let { g ->
        TextInputDialog(
            title = "Rename Gesture",
            label = "Gesture name",
            initialValue = g.name,
            confirmText = "Save",
            onDismiss = { renamingGesture = null },
            onConfirm = {
                onRenameGesture(g.id, it)
                renamingGesture = null
            }
        )
    }

    deletingGesture?.let { g ->
        ConfirmActionDialog(
            title = "Delete Gesture?",
            message = "Delete \"${g.name}\" (${g.strokes.size} strokes)? This cannot be undone.",
            confirmText = "Delete",
            destructive = true,
            onDismiss = { deletingGesture = null },
            onConfirm = { onDeleteGesture(g.id) }
        )
    }

    tuningGesture?.let { g ->
        GesturePlaybackDialog(
            gesture = g,
            onDismiss = { tuningGesture = null },
            onSave = { forever, count, speed, delay ->
                onUpdatePlayback(g.id, forever, count, speed, delay)
                tuningGesture = null
            }
        )
    }
}

@Composable
private fun GestureCard(
    gesture: RecordedGesture,
    onPlay: () -> Unit,
    onTune: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = AppTheme.colors
    val repeatText = if (gesture.repeatForever) "Loop ∞" else "${gesture.repeatCount}×"
    GlassCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GestureMiniPreview(
                gesture = gesture,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF070C1B))
                    .border(1.dp, ext.glassBorder, RoundedCornerShape(14.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(gesture.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${gesture.strokes.size} stroke${if (gesture.strokes.size == 1) "" else "s"} • ${formatDuration(gesture.totalDurationMs)} • $repeatText • ${String.format(Locale.US, "%.1fx", gesture.speedMultiplier)}",
                    style = MonoReadoutStyle,
                    color = ext.neonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Recorded ${formatTimestamp(gesture.createdAtMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Button(
                onClick = onPlay,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Replay")
            }
            Row {
                IconButton(onClick = onTune) { Icon(Icons.Rounded.Tune, contentDescription = "Playback settings") }
                IconButton(onClick = onRename) { Icon(Icons.Rounded.Edit, contentDescription = "Rename gesture") }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete gesture", tint = ext.statusError)
                }
            }
        }
    }
}

@Composable
private fun GestureMiniPreview(
    gesture: RecordedGesture,
    modifier: Modifier = Modifier
) {
    val ext = AppTheme.colors
    Canvas(modifier = modifier.padding(6.dp)) {
        val sw = gesture.sourceWidth.coerceAtLeast(1).toFloat()
        val sh = gesture.sourceHeight.coerceAtLeast(1).toFloat()
        val sx = size.width / sw
        val sy = size.height / sh
        gesture.strokes.forEach { stroke ->
            val pts = stroke.points
            if (pts.isEmpty()) return@forEach
            if (stroke.isTap) {
                drawCircle(ext.neonCyan, radius = 3.dp.toPx(), center = Offset(pts.first().x * sx, pts.first().y * sy))
            } else {
                val path = Path().apply {
                    moveTo(pts.first().x * sx, pts.first().y * sy)
                    for (i in 1 until pts.size) {
                        lineTo(pts[i].x * sx, pts[i].y * sy)
                    }
                }
                drawPath(
                    path = path,
                    color = ext.neonViolet,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
private fun PracticeRecorderDialog(
    onDismiss: () -> Unit,
    onSave: (String, List<GestureStroke>, Int, Int) -> Unit
) {
    val ext = AppTheme.colors
    val session = remember { GestureRecorder.CaptureSession() }
    var revision by remember { mutableIntStateOf(0) }
    val activeDrag = remember { mutableStateListOf<GesturePoint>() }
    var canvasSize by remember { mutableStateOf(IntSize(800, 1200)) }
    var gestureName by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Gesture Canvas", style = MaterialTheme.typography.titleLarge)
                        val count = revision.let { session.strokes.size }
                        Text(
                            "$count captured stroke${if (count == 1) "" else "s"}",
                            style = MonoReadoutStyle,
                            color = ext.neonCyan
                        )
                    }
                    Row {
                        IconButton(
                            onClick = {
                                if (session.undoLast()) revision++
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo stroke")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close canvas")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF060B18))
                        .border(1.5.dp, ext.statusError.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            detectTapGestures { pos ->
                                val now = System.currentTimeMillis()
                                session.onDown(pos.x, pos.y, now)
                                session.onUp(pos.x, pos.y, now + 45L)
                                revision++
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { pos ->
                                    val now = System.currentTimeMillis()
                                    session.onDown(pos.x, pos.y, now)
                                    activeDrag.clear()
                                    activeDrag.add(GesturePoint(pos.x, pos.y))
                                },
                                onDrag = { change, _ ->
                                    val p = change.position
                                    session.onMove(p.x, p.y, System.currentTimeMillis())
                                    activeDrag.add(GesturePoint(p.x, p.y))
                                },
                                onDragEnd = {
                                    val last = activeDrag.lastOrNull()
                                    if (last != null) {
                                        session.onUp(last.x, last.y, System.currentTimeMillis())
                                    }
                                    activeDrag.clear()
                                    revision++
                                },
                                onDragCancel = {
                                    activeDrag.clear()
                                }
                            )
                        }
                ) {
                    val strokeList = remember(revision) { session.strokes }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Subtle grid
                        val step = 36.dp.toPx()
                        var x = step
                        while (x < size.width) {
                            drawLine(Color(0x14FFFFFF), Offset(x, 0f), Offset(x, size.height))
                            x += step
                        }
                        var y = step
                        while (y < size.height) {
                            drawLine(Color(0x14FFFFFF), Offset(0f, y), Offset(size.width, y))
                            y += step
                        }
                        strokeList.forEach { s ->
                            if (s.points.isEmpty()) return@forEach
                            if (s.isTap) {
                                val p = s.points.first()
                                drawCircle(ext.neonViolet.copy(alpha = 0.25f), 20.dp.toPx(), Offset(p.x, p.y))
                                drawCircle(ext.neonViolet, 8.dp.toPx(), Offset(p.x, p.y))
                            } else {
                                val path = Path().apply {
                                    moveTo(s.points.first().x, s.points.first().y)
                                    s.points.drop(1).forEach { lineTo(it.x, it.y) }
                                }
                                drawPath(path, ext.neonViolet, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                        }
                        if (activeDrag.size >= 2) {
                            val path = Path().apply {
                                moveTo(activeDrag.first().x, activeDrag.first().y)
                                activeDrag.drop(1).forEach { lineTo(it.x, it.y) }
                            }
                            drawPath(path, ext.neonCyan, style = Stroke(4.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                    if (strokeList.isEmpty() && activeDrag.isEmpty()) {
                        Text(
                            text = "Tap or drag to trace gestures",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color(0x99CBD5E1),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = gestureName,
                    onValueChange = { gestureName = it },
                    label = { Text("Recording name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                val hasStrokes = remember(revision) { session.strokes.isNotEmpty() }
                GradientButton(
                    text = "Save Gesture",
                    icon = Icons.Rounded.PlayArrow,
                    enabled = hasStrokes,
                    onClick = {
                        onSave(gestureName, session.strokes, canvasSize.width, canvasSize.height)
                    }
                )
            }
        }
    }
}

@Composable
private fun GesturePlaybackDialog(
    gesture: RecordedGesture,
    onDismiss: () -> Unit,
    onSave: (Boolean, Int, Float, Long) -> Unit
) {
    var repeatForever by remember(gesture) { mutableStateOf(gesture.repeatForever) }
    var repeatCount by remember(gesture) { mutableIntStateOf(gesture.repeatCount) }
    var speed by remember(gesture) { mutableStateOf(gesture.speedMultiplier) }
    var loopDelay by remember(gesture) { mutableStateOf(gesture.loopDelayMs.toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Playback Settings", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Repeat Indefinitely", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = repeatForever, onCheckedChange = { repeatForever = it })
                }
                if (!repeatForever) {
                    NumericStepperRow(
                        label = "Repeat Count",
                        value = repeatCount,
                        onValueChange = { repeatCount = it },
                        range = 1..1000
                    )
                }
                LabeledSliderRow(
                    label = "Playback Speed",
                    valueText = String.format(Locale.US, "%.2fx", speed),
                    value = speed,
                    onValueChange = { speed = ((it * 4f).roundToInt() / 4f).coerceIn(0.25f, 3.0f) },
                    valueRange = 0.25f..3.0f
                )
                LabeledSliderRow(
                    label = "Delay Between Loops",
                    valueText = "${loopDelay.roundToInt()}ms",
                    value = loopDelay,
                    onValueChange = { loopDelay = (it / 50f).roundToInt() * 50f },
                    valueRange = 100f..5000f
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(repeatForever, repeatCount, speed, loopDelay.roundToInt().toLong()) }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
