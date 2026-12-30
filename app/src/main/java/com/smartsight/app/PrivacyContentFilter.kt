package com.smartsight.app

object PrivacyContentFilter {

    fun isRestricted(
        category: String,
        itemName: String,
        decisions: List<PrivacyDecision>
    ): Boolean {

        return decisions.any { decision ->

            val categoryMatches =
                decision.category.equals(
                    category,
                    ignoreCase = true
                )

            val itemMatches =
                decision.itemName.trim() == "*" ||
                        decision.itemName.trim().equals(
                            itemName.trim(),
                            ignoreCase = true
                        )

            categoryMatches &&
                    itemMatches &&
                    decision.isHidden
        }
    }
}

