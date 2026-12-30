
package com.smartsight.app.data

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseProvider {

    @Volatile
    private var INSTANCE: AppDatabase? = null

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS people (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    groupName TEXT NOT NULL,
                    photoPath TEXT
                )
                """.trimIndent()
            )
        }
    }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS privacy_rules (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    targetType TEXT NOT NULL,
                    targetName TEXT NOT NULL,
                    category TEXT NOT NULL,
                    itemName TEXT NOT NULL,
                    isHidden INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    fun getDatabase(context: Context): AppDatabase {
        return INSTANCE ?: synchronized(this) {
            val instance = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "smartsight_database"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()

            INSTANCE = instance
            instance
        }
    }
}
