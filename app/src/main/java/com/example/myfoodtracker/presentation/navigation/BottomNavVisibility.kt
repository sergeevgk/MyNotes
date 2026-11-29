package com.example.myfoodtracker.presentation.navigation

import com.example.myfoodtracker.R

/**
 * Centralizes bottom navigation visibility and top-level destination rules (AD-13).
 */
object BottomNavVisibility {

    val bottomNavDestinationIds: Set<Int> = setOf(
        R.id.calendarFragment,
        R.id.dashboardFragment,
        R.id.settingsFragment
    )

    val topLevelDestinationIds: Set<Int> = setOf(
        R.id.passcodeAuthFragment,
        R.id.calendarFragment,
        R.id.dashboardFragment,
        R.id.settingsFragment
    )

    fun shouldShowBottomNav(destinationId: Int): Boolean {
        return destinationId in bottomNavDestinationIds
    }
}
