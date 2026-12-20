package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.SonoraDao
import com.example.data.local.SonoraDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SonoraDatabase {
        return Room.databaseBuilder(
            context,
            SonoraDatabase::class.java,
            "sonora_music.db"
        )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    @Provides
    @Singleton
    fun provideSonoraDao(database: SonoraDatabase): SonoraDao = database.sonoraDao()
}
