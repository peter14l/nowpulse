package com.nowpulse.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChargeDao {
    @Insert
    suspend fun insert(session: ChargeSessionEntity): Long

    @Update
    suspend fun update(session: ChargeSessionEntity)

    @Query("SELECT * FROM charge_session ORDER BY startedAt DESC LIMIT 100")
    fun observeRecent(): Flow<List<ChargeSessionEntity>>

    @Query("SELECT * FROM charge_session ORDER BY startedAt DESC LIMIT 100")
    suspend fun recent(): List<ChargeSessionEntity>

    @Query("SELECT COUNT(*) FROM charge_session")
    fun observeCount(): Flow<Int>
}

@Dao
interface SotDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: SotSessionEntity)

    @Query("SELECT * FROM sot_session WHERE dateKey = :dateKey LIMIT 1")
    suspend fun byDate(dateKey: String): SotSessionEntity?

    @Query("SELECT * FROM sot_session ORDER BY dateKey DESC LIMIT 30")
    fun observeHistory(): Flow<List<SotSessionEntity>>
}

@Dao
interface PomodoroDao {
    @Insert
    suspend fun insert(log: PomodoroLogEntity): Long

    @Query("SELECT * FROM pomodoro_log ORDER BY startedAt DESC LIMIT 100")
    fun observeRecent(): Flow<List<PomodoroLogEntity>>

    @Query("SELECT COUNT(*) FROM pomodoro_log WHERE phase = 'FOCUS' AND completed = 1")
    fun observeCompletedFocus(): Flow<Int>
}

@Dao
interface GithubDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(repo: GithubRepoEntity)

    @Query("SELECT * FROM github_repo ORDER BY position ASC")
    fun observeAll(): Flow<List<GithubRepoEntity>>

    @Query("DELETE FROM github_repo WHERE fullName = :fullName")
    suspend fun delete(fullName: String)
}

@Dao
interface StepDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: StepDailyEntity)

    @Query("SELECT * FROM step_daily WHERE dateKey = :dateKey LIMIT 1")
    suspend fun byDate(dateKey: String): StepDailyEntity?

    @Query("SELECT * FROM step_daily ORDER BY dateKey DESC LIMIT 30")
    fun observeHistory(): Flow<List<StepDailyEntity>>
}