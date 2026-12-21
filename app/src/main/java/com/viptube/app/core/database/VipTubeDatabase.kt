package com.viptube.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WatchHistoryEntity::class,
        WatchLaterEntity::class,
        SubscriptionEntity::class,
        LocalPlaylistEntity::class,
        PlaylistItemEntity::class,
        SearchHistoryEntity::class,
        RydCacheEntity::class,
        DownloadRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class VipTubeDatabase : RoomDatabase() {
    abstract fun dao(): VipTubeDao

    companion object {
        fun build(context: Context): VipTubeDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                VipTubeDatabase::class.java,
                "viptube.db"
            ).fallbackToDestructiveMigration().build()
        }
    }
}
