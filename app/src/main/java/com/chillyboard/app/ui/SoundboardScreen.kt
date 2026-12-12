package com.chillyboard.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chillyboard.app.ChillyViewModel
import com.chillyboard.app.data.SoundEntry

@Composable
fun SoundboardScreen(vm: ChillyViewModel, onAdd: () -> Unit, onOpenSettings: () -> Unit) {
    val sounds by vm.visibleSounds.collectAsStateWithLifecycle()
    val all by vm.allSounds.collectAsStateWithLifecycle()
    val playing by vm.playing.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val importing by vm.importing.collectAsStateWithLifecycle()
    val capturing by vm.capturingShortcutFor.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<SoundEntry?>(null) }
    var deleting by remember { mutableStateOf<SoundEntry?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 860.dp
        val columns = minOf(settings.gridColumns, maxOf(1, (maxWidth.value / 250f).toInt()))

        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 22.dp)) {
            val actions: @Composable () -> Unit = {
                ChillyButton("Add Sound", onAdd, kind = ButtonKind.Primary, glyph = GlyphKind.Plus)
                ChillyButton("Stop All", vm::stopAll, glyph = GlyphKind.Stop)
                ChillyButton("Settings", onOpenSettings)
            }
            if (wide) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Chilly Board", style = MaterialTheme.typography.titleLarge, color = Chilly.DeepBlue)
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { actions() }
                }
            } else {
                Text("Chilly Board", style = MaterialTheme.typography.titleLarge, color = Chilly.DeepBlue)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { actions() }
            }
            Spacer(Modifier.height(18.dp))

            val search: @Composable (Modifier) -> Unit = { mod ->
                val clear: (@Composable () -> Unit)? = if (query.isNotEmpty()) {
                    { TextButton(onClick = { vm.setQuery("") }) { Text("Clear", color = Chilly.DeepBlue) } }
                } else null
                OutlinedTextField(
                    value = query,
                    onValueChange = vm::setQuery,
                    singleLine = true,
                    placeholder = { Text("Search sounds", color = Chilly.Muted) },
                    trailingIcon = clear,
                    shape = RoundedCornerShape(18.dp),
                    colors = chillyFieldColors(),
                    modifier = mod.onFocusChanged { vm.setTyping(it.isFocused) },
                )
            }
            val master: @Composable (Modifier) -> Unit = { mod ->
                VolumeSlider("Master volume", settings.masterVolume, vm::setMasterVolume, mod)
            }
            if (wide) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    search(Modifier.weight(1f))
                    master(Modifier.weight(1f))
                }
            } else {
                search(Modifier.fillMaxWidth())
                master(Modifier.fillMaxWidth())
            }

            if (importing) {
                LinearProgressIndicator(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    color = Chilly.Blue, trackColor = Chilly.Frost,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Text("Sound library", style = MaterialTheme.typography.titleMedium, color = Chilly.Ink)
                Spacer(Modifier.weight(1f))
                Text(
                    if (all.size == 1) "1 sound" else "${all.size} sounds",
                    style = MaterialTheme.typography.bodyMedium, color = Chilly.Muted,
                )
            }
            Spacer(Modifier.height(12.dp))

            if (all.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("No sounds yet", style = MaterialTheme.typography.titleMedium, color = Chilly.Muted)
                        ChillyButton("Add Sound", onAdd, kind = ButtonKind.Primary, glyph = GlyphKind.Plus)
                    }
                }
            } else if (sounds.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No matching sounds", style = MaterialTheme.typography.titleMedium, color = Chilly.Muted)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 6.dp, bottom = 32.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(sounds, key = { it.id }) { entry ->
                        SoundPad(
                            entry = entry,
                            isPlaying = playing.contains(entry.id),
                            onPlay = { vm.play(entry.id) },
                            onStop = { vm.stop(entry.id) },
                            onVolume = { vm.setVolume(entry.id, it) },
                            onVolumeFinished = vm::persist,
                            onLoop = { vm.setLoop(entry.id, it) },
                            onRename = { renaming = entry },
                            onShortcut = { vm.startCapture(entry.id) },
                            onClearShortcut = { vm.clearShortcut(entry.id) },
                            onDelete = { deleting = entry },
                        )
                    }
                }
            }
        }

        capturing?.let { id ->
            ShortcutOverlay(all.firstOrNull { it.id == id }?.name.orEmpty(), vm::cancelCapture)
        }
    }

    renaming?.let { entry ->
        RenameDialog(
            initial = entry.name,
            onConfirm = { vm.rename(entry.id, it); renaming = null },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { entry ->
        ConfirmDialog(
            title = "Delete sound",
            message = "Remove \"${entry.name}\" from the library?",
            confirmText = "Delete",
            onConfirm = { vm.delete(entry.id); deleting = null },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun SoundPad(
    entry: SoundEntry,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onStop: () -> Unit,
    onVolume: (Float) -> Unit,
    onVolumeFinished: () -> Unit,
    onLoop: (Boolean) -> Unit,
    onRename: () -> Unit,
    onShortcut: () -> Unit,
    onClearShortcut: () -> Unit,
    onDelete: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val elevation by animateDpAsState(if (isPlaying) 12.dp else if (hovered) 9.dp else 3.dp, tween(160), label = "elev")
    val border by animateColorAsState(
        if (isPlaying) Chilly.Blue else if (hovered) Chilly.Sky else Chilly.Line, tween(160), label = "border"
    )
    val scale by animateFloatAsState(if (hovered) 1.015f else 1f, tween(160), label = "scale")
    val shape = RoundedCornerShape(26.dp)
    var menuOpen by remember { mutableStateOf(false) }

    Column(
        Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(elevation, shape, ambientColor = Chilly.Blue, spotColor = Chilly.Blue)
            .clip(shape)
            .background(if (isPlaying) Color(0xFFF3FAFE) else Color.White)
            .border(if (isPlaying) 3.dp else 1.dp, border, shape)
            .hoverable(source)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Chilly.Ink,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val detail = buildString {
                    append(formatDuration(entry.durationMs))
                    if (entry.shortcutKeyCode != 0) append("   Key ${keyLabel(entry.shortcutKeyCode)}")
                    if (isPlaying) append("   Playing")
                }
                Text(detail, style = MaterialTheme.typography.bodySmall, color = if (isPlaying) Chilly.Blue else Chilly.Muted)
            }
            Box {
                TextButton(onClick = { menuOpen = true }) { Text("More", color = Chilly.DeepBlue) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, modifier = Modifier.background(Color.White)) {
                    DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; onRename() })
                    DropdownMenuItem(text = { Text("Set shortcut") }, onClick = { menuOpen = false; onShortcut() })
                    if (entry.shortcutKeyCode != 0) {
                        DropdownMenuItem(text = { Text("Clear shortcut") }, onClick = { menuOpen = false; onClearShortcut() })
                    }
                    DropdownMenuItem(
                        text = { Text("Delete", color = Chilly.Alert) },
                        onClick = { menuOpen = false; onDelete() },
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChillyButton("Play", onPlay, Modifier.weight(1f), ButtonKind.Primary, glyph = GlyphKind.Play)
            ChillyButton("Stop", onStop, Modifier.weight(1f), ButtonKind.Soft, glyph = GlyphKind.Stop)
        }
        VolumeSlider("Volume", entry.volume, onVolume, onFinished = onVolumeFinished)
        ToggleRow("Loop", entry.loop, onLoop)
    }
}
