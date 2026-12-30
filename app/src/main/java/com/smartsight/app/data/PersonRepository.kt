
package com.smartsight.app.data

class PersonRepository(
    private val personDao: PersonDao
) {

    suspend fun addPerson(
        name: String,
        groupName: String,
        photoPath: String? = null
    ) {
        val person = PersonEntity(
            name = name,
            groupName = groupName,
            photoPath = photoPath
        )

        personDao.insertPerson(person)
    }

    suspend fun getPeople(): List<PersonEntity> {
        return personDao.getAllPeople()
    }

    suspend fun removePerson(person: PersonEntity) {
        personDao.deletePerson(person)
    }
}
