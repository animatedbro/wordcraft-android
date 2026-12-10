package com.artcraft.wordcraft.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

@Composable
fun ShortcutsHelpDialog(onDismiss: () -> Unit) {
    val shortcuts = listOf(
        "Ctrl + B" to "Bold",
        "Ctrl + I" to "Italic",
        "Ctrl + U" to "Underline",
        "Ctrl + Z" to "Undo",
        "Ctrl + Y / Ctrl + Shift + Z" to "Redo",
        "Ctrl + S" to "Save document",
        "Ctrl + F" to "Find & Replace",
        "Ctrl + P" to "Print",
        "Ctrl + A" to "Select all in block",
        "Tab / Shift + Tab" to "Indent / Outdent list or paragraph",
        "Ctrl + Plus / Minus" to "Zoom in / out"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Keyboard Shortcuts") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                for ((keys, desc) in shortcuts) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(desc, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            keys,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
