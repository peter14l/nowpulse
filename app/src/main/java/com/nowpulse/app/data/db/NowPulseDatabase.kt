package com.nowpulse.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChargeSessionEntity::class,
        SotSessionEntity::class,
        PomodoroLogEntity::class,
        GithubRepoEntity::class,
        StepDailyEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class NowPulseDatabase : RoomDatabase() {
    abstract fun chargeDao(): ChargeDao
    abstract fun sotDao(): SotDao
    abstract fun pomodoroDao(): PomodoroDao
    abstract fun githubDao(): GithubDao
    abstract fun stepDao(): StepDao

    companion object {
        @Volatile
        private var INSTANCE: NowPulseDatabase? = null

        fun get(context: Context): NowPulseDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NowPulseDatabase::class.java,
                    "nowpulse.db",
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}