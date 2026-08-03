package com.anish18.classflow.core.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "holidays")
data class Holiday(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: String, // yyyy-MM-dd
    val reason: String,
    val isAcademic: Boolean = true
)
