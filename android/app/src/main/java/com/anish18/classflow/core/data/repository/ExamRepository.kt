package com.anish18.classflow.core.data.repository

import androidx.room.withTransaction
import com.anish18.classflow.core.data.database.TimetableDatabase
import com.anish18.classflow.core.data.database.dao.ExamDao
import com.anish18.classflow.core.data.database.dao.SyllabusTopicDao
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.util.TimeParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExamRepository @Inject constructor(
    private val database: TimetableDatabase,
    private val examDao: ExamDao,
    private val syllabusTopicDao: SyllabusTopicDao
) {
    private fun sortExams(exams: List<Exam>): List<Exam> = exams.sortedWith(
        compareBy<Exam>(
            { it.examDate },
            { TimeParser.parseMinutesOrNull(it.examTime) ?: Int.MAX_VALUE },
            { it.examTime }
        )
    )

    fun getAllExamsFlow(): Flow<List<Exam>> {
        return examDao.getAllExamsFlow().map(::sortExams)
    }

    fun getExamsForSemester(semesterId: String): Flow<List<Exam>> {
        return examDao.getExamsForSemester(semesterId).map(::sortExams)
    }

    fun getPendingExamsForSemester(semesterId: String): Flow<List<Exam>> {
        return examDao.getPendingExamsForSemester(semesterId).map(::sortExams)
    }

    fun getUpcomingExams(todayDate: String): Flow<List<Exam>> {
        return examDao.getUpcomingExams(todayDate).map(::sortExams)
    }

    suspend fun getExamById(id: Long): Exam? {
        return examDao.getExamById(id)
    }

    suspend fun addExam(exam: Exam): Long {
        return examDao.insertExam(exam)
    }

    suspend fun updateExam(exam: Exam) {
        examDao.updateExam(exam)
    }

    suspend fun deleteExam(exam: Exam) {
        database.withTransaction {
            syllabusTopicDao.clearLinkedExamId(exam.id.toString())
            examDao.deleteExam(exam)
        }
    }

    suspend fun getExamsBySemester(semesterId: String): List<Exam> {
        return sortExams(examDao.getExamsBySemesterSuspend(semesterId))
    }

    suspend fun deleteExamsByCourse(courseId: String) {
        database.withTransaction {
            val examIds = examDao.getExamIdsByCourse(courseId)
            examIds.forEach { id ->
                syllabusTopicDao.clearLinkedExamId(id.toString())
            }
            examDao.deleteExamsByCourse(courseId)
        }
    }
}
