package com.ar1325.jarvis.core.ai

sealed interface LocalAiStatus {
    data object MissingModel : LocalAiStatus
    data object Downloading : LocalAiStatus
    data object Loading : LocalAiStatus
    data object Ready : LocalAiStatus
    data class Error(val message: String) : LocalAiStatus
}
