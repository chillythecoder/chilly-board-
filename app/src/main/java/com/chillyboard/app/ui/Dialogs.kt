package com.chillyboard.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun chillyFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Chilly.Blue,
    unfocusedBorderColor = Chilly.Line,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    cursorColor = Chilly.Blue,
    focusedTextColor = Chilly.Ink,
    unfocusedTextColor = Chilly.Ink,
)

@Composable
fun RenameDialog(initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Rename sound", style = MaterialTheme.typography.titleMedium, color = Chilly.Ink) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(60) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = chillyFieldColors(),
            )
        },
        confirmButton = {
            ChillyButton("Save", { onConfirm(text) }, kind = ButtonKind.Primary, enabled = text.isNotBlank())
        },
        dismissButton = { ChillyButton("Cancel", onDismiss) },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title, style = MaterialTheme.typography.titleMedium, color = Chilly.Ink) },
        text = { Text(message, style = MaterialTheme.typography.bodyLarge, color = Chilly.Muted) },
        confirmButton = { ChillyButton(confirmText, onConfirm, kind = ButtonKind.Danger) },
        dismissButton = { ChillyButton("Cancel", onDismiss) },
    )
}

/** Inline overlay (not a separate window) so key events still reach the activity. */
@Composable
fun ShortcutOverlay(soundName: String, onCancel: () -> Unit) {
    BackHandler(onBack = onCancel)
    Box(
        Modifier
            .fillMaxSize()
            .background(Chilly.Ink.copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .padding(24.dp)
                .shadow(16.dp, shape)
                .background(Color.White, shape)
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(soundName, style = MaterialTheme.typography.titleMedium, color = Chilly.Ink, maxLines = 2)
            Text(
                "Press a key or controller button",
                style = MaterialTheme.typography.bodyLarge,
                color = Chilly.Muted,
            )
            ChillyButton("Cancel", onCancel)
        }
    }
}
