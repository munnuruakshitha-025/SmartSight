




package com.smartsight.app.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        OwnerEntity::class,
        PersonEntity::class,
        PrivacyRuleEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun ownerDao(): OwnerDao

    abstract fun personDao(): PersonDao

    abstract fun privacyRuleDao(): PrivacyRuleDao
}


