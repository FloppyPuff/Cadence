package app.cadence.android.di

import android.content.Context
import androidx.room.Room
import app.cadence.android.data.local.db.ScheduleDatabase
import app.cadence.android.data.local.db.dao.CourseDao
import app.cadence.android.data.local.db.dao.ScheduleSwapDao
import app.cadence.android.data.local.db.dao.ScheduleTableDao
import app.cadence.android.data.local.db.dao.TimeTableTemplateDao
import app.cadence.android.data.repository.ScheduleRepository
import app.cadence.android.data.repository.ScheduleRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideScheduleDatabase(
        @ApplicationContext context: Context,
    ): ScheduleDatabase {
        return Room.databaseBuilder(
            context,
            ScheduleDatabase::class.java,
            ScheduleDatabase.DATABASE_NAME,
        )
            .addMigrations(
                ScheduleDatabase.MIGRATION_1_2,
                ScheduleDatabase.MIGRATION_2_3,
            )
            .build()
    }

    @Provides
    fun provideTimeTableTemplateDao(db: ScheduleDatabase): TimeTableTemplateDao =
        db.timeTableTemplateDao()

    @Provides
    fun provideScheduleTableDao(db: ScheduleDatabase): ScheduleTableDao =
        db.scheduleTableDao()

    @Provides
    fun provideCourseDao(db: ScheduleDatabase): CourseDao =
        db.courseDao()

    @Provides
    fun provideScheduleSwapDao(db: ScheduleDatabase): ScheduleSwapDao =
        db.scheduleSwapDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindScheduleRepository(
        impl: ScheduleRepositoryImpl,
    ): ScheduleRepository
}
