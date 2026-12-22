package com.smartschool.attendance.di

import android.content.Context
import androidx.room.Room
import com.smartschool.attendance.data.local.AttendanceDatabase
import com.smartschool.attendance.data.local.DatabaseSeedCallback
import com.smartschool.attendance.data.repository.AttendanceRepositoryImpl
import com.smartschool.attendance.domain.repository.AttendanceRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        dbProvider: Provider<AttendanceDatabase>
    ): AttendanceDatabase = Room.databaseBuilder(
        context,
        AttendanceDatabase::class.java,
        AttendanceDatabase.DB_NAME
    )
        .addCallback(DatabaseSeedCallback(dbProvider))
        .build()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAttendanceRepository(
        impl: AttendanceRepositoryImpl
    ): AttendanceRepository
}
