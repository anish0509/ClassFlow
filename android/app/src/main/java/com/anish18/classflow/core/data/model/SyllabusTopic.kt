package com.anish18.classflow.core.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "syllabus_topics",
    foreignKeys = [
        ForeignKey(
            entity = Course::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["courseId"]),
        Index(value = ["linkedExamId"])
    ]
)
data class SyllabusTopic(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val courseId: String,
    val unitTitle: String = "Unit 1",
    val topicTitle: String,
    val isCompleted: Boolean = false,
    val linkedExamId: String? = null,
    val estimatedMinutes: Int = 45,
    val sortOrder: Int = 0
)
