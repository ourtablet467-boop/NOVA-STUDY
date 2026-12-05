package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AcademicProfileEntity::class,
        ScheduleProfileEntity::class,
        UserPreferencesEntity::class,
        SubjectEntity::class,
        PersonalMemoryEntity::class,
        AcademicRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NovaLocalDatabase : RoomDatabase() {
    abstract fun academicProfileDao(): AcademicProfileDao
    abstract fun scheduleProfileDao(): ScheduleProfileDao
    abstract fun userPreferencesDao(): UserPreferencesDao
    abstract fun subjectDao(): SubjectDao
    abstract fun personalMemoryDao(): PersonalMemoryDao
    abstract fun academicRecordDao(): AcademicRecordDao

    companion object {
        @Volatile
        private var INSTANCE: NovaLocalDatabase? = null

        fun getInstance(context: Context): NovaLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NovaLocalDatabase::class.java,
                    "nova_study_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
