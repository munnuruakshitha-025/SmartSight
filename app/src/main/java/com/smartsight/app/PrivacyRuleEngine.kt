
package com.smartsight.app

import com.smartsight.app.data.PrivacyRuleDao

data class PrivacyDecision(
    val category: String,
    val itemName: String,
    val isHidden: Boolean,
    val reason: String
)

class PrivacyRuleEngine(
    private val privacyRuleDao: PrivacyRuleDao
) {

    suspend fun evaluatePrivacy(
        recognizedPeople: List<RecognizedPerson>
    ): List<PrivacyDecision> {

        val rules = privacyRuleDao.getAllRules()
        val decisions = mutableListOf<PrivacyDecision>()

        // Collect privacy targets from all recognized faces.
        val targets = recognizedPeople.flatMap { person ->

            if (person.isKnown) {
                listOf(
                    "PERSON" to person.personName,
                    "GROUP" to person.groupName
                )
            } else {
                listOf("GROUP" to "Unknown")
            }

        }.distinct()

        // Find rules matching the detected people.
        val applicableRules = rules.filter { rule ->
            (rule.targetType to rule.targetName) in targets
        }

        val groupedRules = applicableRules.groupBy {
            it.category
        }

        for ((category, categoryRules) in groupedRules) {

            val itemNames = categoryRules
                .filter { it.itemName != "*" }
                .map { it.itemName }
                .distinct()

            val wildcardRules = categoryRules.filter {
                it.itemName == "*"
            }

            // Hidden wins over Visible for all applicable rules.
            if (wildcardRules.isNotEmpty()) {

                val hideAll = wildcardRules.any {
                    it.isHidden
                }

                decisions.add(
                    PrivacyDecision(
                        category = category,
                        itemName = "*",
                        isHidden = hideAll,
                        reason = if (hideAll) {
                            "At least one applicable rule hides all items."
                        } else {
                            "All applicable all-items rules allow visibility."
                        }
                    )
                )
            }

            // Evaluate individual items.
            for (item in itemNames) {

                val matchingRules = categoryRules.filter {
                    it.itemName == item || it.itemName == "*"
                }

                val shouldHide = matchingRules.any {
                    it.isHidden
                }

                decisions.add(
                    PrivacyDecision(
                        category = category,
                        itemName = item,
                        isHidden = shouldHide,
                        reason = if (shouldHide) {
                            "At least one applicable rule restricts this item."
                        } else {
                            "No applicable rule hides this item."
                        }
                    )
                )
            }
        }

        return decisions
    }
}
