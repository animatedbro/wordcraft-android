package com.artcraft.wordcraft.data.db

import androidx.compose.runtime.Immutable

import androidx.room.Entity
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "recent_documents")
data class RecentDocEntity(
    @PrimaryKey val id: String,
    val uriString: String?,
    val title: String,
    val previewText: String,
    val formatBadge: String,
    val fileSizeBytes: Long,
    val lastModifiedMs: Long,
    val isPinned: Boolean = false,
    val workingFileName: String? = null
)
