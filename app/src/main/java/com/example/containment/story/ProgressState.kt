package com.example.containment.story

/**
 * Confirmed WIP progress facts, independent of screens and sensor timers.
 *
 * Event validation and state updates belong to TASK-A2-02. Access rules check
 * every prerequisite even when a manually constructed state is inconsistent.
 */
data class ProgressState(
    val tutorialCompleted: Boolean = false,
    val p1Completed: Boolean = false,
    val firstRecordViewed: Boolean = false,
    val p2Completed: Boolean = false,
    val secondRecordViewed: Boolean = false,
    val p3Completed: Boolean = false,
    val thirdRecordViewed: Boolean = false,
    val p4Completed: Boolean = false,
    val p4ResultViewed: Boolean = false,
)
