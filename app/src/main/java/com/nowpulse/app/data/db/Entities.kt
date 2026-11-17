package com.nowpulse.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One row per completed (or in-progress) charging session. */
@Entity(tableName = "charge_session")
data class ChargeSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long?,
    val startLevel: Int,
    val endLevel: Int,
    val peakWattage: Double,
    val peakTempC: Double,
    val chargerTier: String,
)

/** Daily screen-on time / drain aggregate. Keyed by calendar date. */
@Entity(tableName = "sot_session", indices = [Index(value = ["dateKey"], unique = true)])
data class SotSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateKey: String,
    val screenOnMs: Long,
    val screenOffMs: Long,
    val batteryStart: Int,
    val batteryEnd: Int,
    val updatedAt: Long,
)

/** One row per finished Pomodoro phase. */
@Entity(tableName = "pomodoro_log")
data class PomodoroLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val phase: String,
    val startedAt: Long,
    val endedAt: Long,
    val durationMs: Long,
    val completed: Boolean,
    val taskLabel: String,
)

/** A watched GitHub repository for the CI watcher module. */
@Entity(tableName = "github_repo")
data class GithubRepoEntity(
    @PrimaryKey val fullName: String,
    val owner: String,
    val repo: String,
    val label: String,
    val position: Int,
)

/** Daily step counter aggregate. Keyed by calendar date. */
@Entity(tableName = "step_daily", indices = [Index(value = ["dateKey"], unique = true)])
data class StepDailyEntity(
    @PrimaryKey val dateKey: String,
    val steps: Int,
    val cadence: Int,
    val goal: Int,
    val updatedAt: Long,
)