
package com.smartsight.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Delete

@Dao
interface PersonDao {

    @Insert
    suspend fun insertPerson(person: PersonEntity)

    @Query("SELECT * FROM people ORDER BY name ASC")
    suspend fun getAllPeople(): List<PersonEntity>

    @Delete
    suspend fun deletePerson(person: PersonEntity)

}
