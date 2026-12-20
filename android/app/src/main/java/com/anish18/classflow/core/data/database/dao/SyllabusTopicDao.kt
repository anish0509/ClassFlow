package com.anish18.classflow.core.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.anish18.classflow.core.data.model.SyllabusTopic
import kotlinx.coroutines.flow.Flow

@Dao
interface SyllabusTopicDao {
    @Query("SELECT * FROM syllabus_topics ORDER BY courseId ASC, sortOrder ASC, unitTitle ASC, topicTitle ASC")
    fun getAllSyllabusTopicsFlow(): Flow<List<SyllabusTopic>>

    @Query("SELECT * FROM syllabus_topics ORDER BY courseId ASC, sortOrder ASC, unitTitle ASC, topicTitle ASC")
    suspend fun getAllSyllabusTopics(): List<SyllabusTopic>

    @Query("SELECT * FROM syllabus_topics WHERE courseId = :courseId ORDER BY sortOrder ASC, unitTitle ASC, topicTitle ASC")
    fun getTopicsForCourseFlow(courseId: String): Flow<List<SyllabusTopic>>

    @Query("SELECT * FROM syllabus_topics WHERE courseId = :courseId ORDER BY sortOrder ASC, unitTitle ASC, topicTitle ASC")
    suspend fun getTopicsForCourse(courseId: String): List<SyllabusTopic>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTopic(topic: SyllabusTopic)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTopics(topics: List<SyllabusTopic>)

    @Update
    suspend fun updateTopic(topic: SyllabusTopic)

    @Delete
    suspend fun deleteTopic(topic: SyllabusTopic)

    @Query("DELETE FROM syllabus_topics WHERE id = :topicId")
    suspend fun deleteTopicById(topicId: String)

    @Query("DELETE FROM syllabus_topics WHERE courseId = :courseId")
    suspend fun deleteTopicsForCourse(courseId: String)

    @Query("UPDATE syllabus_topics SET linkedExamId = NULL WHERE linkedExamId = :examId")
    suspend fun clearLinkedExamId(examId: String)
}
