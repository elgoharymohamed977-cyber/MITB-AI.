package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationEntity::class,
        ChatMessageEntity::class,
        UserMemoryEntity::class,
        TaskReminderEntity::class,
        VaultSecretEntity::class,
        GeneratedImageEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MitbDatabase : RoomDatabase() {
    abstract fun mitbDao(): MitbDao

    companion object {
        @Volatile
        private var INSTANCE: MitbDatabase? = null

        fun getInstance(context: Context): MitbDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MitbDatabase::class.java,
                    "mitb_local_vault.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
