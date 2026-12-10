package com.artcraft.wordcraft.ui.editor

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.artcraft.wordcraft.model.Align
import com.artcraft.wordcraft.model.Block

@Composable
fun ImageBlockView(
    block: Block.ImageBlock,
    mediaBytes: ByteArray?,
    isEditMode: Boolean,
    zoom: Float,
    onClick: () -> Unit
) {
    val imageBitmap = remember(block.mediaKey, mediaBytes) {
        mediaBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    val alignment = when (block.align) {
        Align.CENTER -> Alignment.Center
        Align.RIGHT -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = alignment
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = block.altText.ifBlank { "Document image" },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width((block.widthPt * zoom * 0.72f).dp)
                    .height((block.heightPt * zoom * 0.72f).dp)
                    .then(
                        if (isEditMode) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        else Modifier
                    )
                    .clickable(enabled = isEditMode, onClick = onClick)
            )
        } else {
            Text(
                text = "[Missing image: ${block.altText.ifBlank { block.mediaKey }}]",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
