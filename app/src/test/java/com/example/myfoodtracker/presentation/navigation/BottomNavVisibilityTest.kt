package com.example.myfoodtracker.presentation.navigation

import com.example.myfoodtracker.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomNavVisibilityTest {

    @Test
    fun `bottom nav is visible on all three top-level tabs`() {
        assertTrue(BottomNavVisibility.shouldShowBottomNav(R.id.calendarFragment))
        assertTrue(BottomNavVisibility.shouldShowBottomNav(R.id.dashboardFragment))
        assertTrue(BottomNavVisibility.shouldShowBottomNav(R.id.settingsFragment))
    }

    @Test
    fun `bottom nav is hidden on auth setup recipe detail and unknown destinations`() {
        assertFalse(BottomNavVisibility.shouldShowBottomNav(R.id.passcodeAuthFragment))
        assertFalse(BottomNavVisibility.shouldShowBottomNav(R.id.profileSetupFragment))
        assertFalse(BottomNavVisibility.shouldShowBottomNav(R.id.recipeListFragment))
        assertFalse(BottomNavVisibility.shouldShowBottomNav(R.id.recipeBuilderFragment))
        assertFalse(BottomNavVisibility.shouldShowBottomNav(0))
        assertFalse(BottomNavVisibility.shouldShowBottomNav(-1))
    }

    @Test
    fun `bottomNavDestinationIds contains exactly the three bottom nav tabs`() {
        assertEquals(
            setOf(
                R.id.calendarFragment,
                R.id.dashboardFragment,
                R.id.settingsFragment
            ),
            BottomNavVisibility.bottomNavDestinationIds
        )
    }

    @Test
    fun `topLevelDestinationIds contains exactly auth and all three bottom nav tabs`() {
        assertEquals(
            setOf(
                R.id.passcodeAuthFragment,
                R.id.calendarFragment,
                R.id.dashboardFragment,
                R.id.settingsFragment
            ),
            BottomNavVisibility.topLevelDestinationIds
        )
    }
}
