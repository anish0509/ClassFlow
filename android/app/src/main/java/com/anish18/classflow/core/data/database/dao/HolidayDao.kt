package com.anish18.classflow.core.data.database.dao

import androidx.room.*
import com.anish18.classflow.core.data.model.Holiday
import kotlinx.coroutines.flow.Flow

@Dao
interface HolidayDao {
    @Query("SELECT * FROM holidays ORDER BY date ASC")
    fun getAllHolidaysFlow(): Flow<List<Holiday>>

    @Query("SELECT * FROM holidays ORDER BY date ASC")
    suspend fun getAllHolidays(): List<Holiday>

    @Query("SELECT * FROM holidays WHERE date = :date")
    suspend fun getHolidaysByDate(date: String): List<Holiday>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHoliday(holiday: Holiday)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHolidays(holidays: List<Holiday>)

    @Delete
    suspend fun deleteHoliday(holiday: Holiday)

    @Query("DELETE FROM holidays WHERE date = :date")
    suspend fun deleteHolidaysByDate(date: String)
}
