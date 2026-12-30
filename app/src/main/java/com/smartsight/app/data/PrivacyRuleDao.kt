package com.smartsight.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Delete

@Dao
interface PrivacyRuleDao {

    @Insert
    suspend fun insertRule(rule: PrivacyRuleEntity)

    @Query("SELECT * FROM privacy_rules ORDER BY id DESC")
    suspend fun getAllRules(): List<PrivacyRuleEntity>

    @Query(
        """
        SELECT * FROM privacy_rules
        WHERE targetType = :targetType
        AND targetName = :targetName
        """
    )
    suspend fun getRulesForTarget(
        targetType: String,
        targetName: String
    ): List<PrivacyRuleEntity>

    @Delete
    suspend fun deleteRule(rule: PrivacyRuleEntity)

    @Query("DELETE FROM privacy_rules")
    suspend fun deleteAllRules()
}
