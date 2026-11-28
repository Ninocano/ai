package com.example.core.model

/**
 * Core visual and interaction states of the CAPKIDI AI Assistant Orb.
 *
 * Includes all STEP 1 states plus STEP 4 voice pipeline states (`PROCESSING_STT`, `EXECUTING`).
 */
enum class OrbState(
    val displayName: String,
    val statusSubtitle: String
) {
    IDLE(
        displayName = "IDLE",
        statusSubtitle = "Ready • Tap or hold orb to interact"
    ),
    LISTENING(
        displayName = "LISTENING",
        statusSubtitle = "Microphone active • Listening to your voice..."
    ),
    PROCESSING_STT(
        displayName = "PROCESSING_STT",
        statusSubtitle = "Transcribing speech to text (STT)..."
    ),
    THINKING(
        displayName = "THINKING",
        statusSubtitle = "Synthesizing context & reasoning..."
    ),
    EXECUTING(
        displayName = "EXECUTING",
        statusSubtitle = "Running Android tool action..."
    ),
    SPEAKING(
        displayName = "SPEAKING",
        statusSubtitle = "Speaking response (Tap orb to interrupt)..."
    ),
    ERROR(
        displayName = "ERROR",
        statusSubtitle = "Connection or sensor interrupted"
    );

    fun next(): OrbState {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}
