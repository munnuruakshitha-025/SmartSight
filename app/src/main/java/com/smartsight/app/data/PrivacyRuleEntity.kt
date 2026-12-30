package com.smartsight.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "privacy_rules")
data class PrivacyRuleEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    // PERSON or GROUP
    val targetType: String,

    // Person name or group name
    val targetName: String,

    // Apps, Photos, Videos, Files, Contacts, Messages
    val category: String,

    // Specific item name or "*" for all items
    val itemName: String,

    // true = hidden, false = visible
    val isHidden: Boolean = true
)
