

package com.smartsight.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "owner")
data class OwnerEntity(

    @PrimaryKey
    val id: Int = 1,

    val name: String,

    val email: String,

    val passwordHash: ByteArray,

    val passwordSalt: ByteArray
)