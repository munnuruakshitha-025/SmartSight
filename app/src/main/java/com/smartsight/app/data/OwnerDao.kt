


package com.smartsight.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface OwnerDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOwner(owner: OwnerEntity)

    @Query("SELECT * FROM owner LIMIT 1")
    suspend fun getOwner(): OwnerEntity?

    @Query("SELECT COUNT(*) FROM owner")
    suspend fun getOwnerCount(): Int
}
