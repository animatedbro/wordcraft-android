package com.artcraft.wordcraft.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Toc
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artcraft.wordcraft.editor.OutlineItem

@Composable
fun OutlineDrawerContent(
    outline: List<OutlineItem>,
    pageCount: Int,
    onSelectBlock: (Int) -> Unit,
    onJumpToPage: (Int) -> Unit
) {
    ModalDrawerSheet {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.Toc, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Document Outline",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            if (outline.isEmpty()) {
                Text(
                    text = "Add Title or Heading styles to build an outline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    items(outline) { item ->
                        val startPad = (item.level * 14).dp
                        Text(
                            text = item.title,
                            style = if (item.level <= 1) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectBlock(item.blockIndex) }
                                .padding(start = startPad, top = 10.dp, bottom = 10.dp, end = 8.dp)
                        )
                    }
                }
            }

            if (pageCount > 1) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))
                Text("Jump to page ($pageCount)", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(8.dp))
                Row {
                    OutlinedButton(onClick = { onJumpToPage(1) }, modifier = Modifier.padding(end = 8.dp)) {
                        Text("First")
                    }
                    OutlinedButton(onClick = { onJumpToPage(pageCount) }) {
                        Text("Last")
                    }
                }
            }
        }
    }
}
