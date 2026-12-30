package com.smartsight.app

import androidx.compose.runtime.*

object PrivacySession {

    var recognizedPeople by mutableStateOf(
        emptyList<RecognizedPerson>()
    )
        private set

    var privacyDecisions by mutableStateOf(
        emptyList<PrivacyDecision>()
    )
        private set

    var isInitialized by mutableStateOf(false)
        private set

    fun updateSession(
        people: List<RecognizedPerson>,
        decisions: List<PrivacyDecision>
    ) {
        recognizedPeople = people
        privacyDecisions = decisions
        isInitialized = true
    }

    fun clearSession() {
        recognizedPeople = emptyList()
        privacyDecisions = emptyList()
        isInitialized = false
    }
}

