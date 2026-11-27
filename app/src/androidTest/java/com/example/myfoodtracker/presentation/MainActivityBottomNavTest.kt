package com.example.myfoodtracker.presentation

import android.os.Bundle
import android.view.View
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myfoodtracker.MainActivity
import com.example.myfoodtracker.R
import com.example.myfoodtracker.domain.model.UserProfile
import com.example.myfoodtracker.domain.repository.SessionRepository
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class MainActivityBottomNavTest {

    @After
    fun tearDown() {
        GlobalContext.getOrNull()?.get<SessionRepository>()?.clearSession()
    }

    @Test
    fun bottomNavVisibilityAndTabSwitchingMatchDestinationRules() {
        val sessionRepository = GlobalContext.get().get<SessionRepository>()
        sessionRepository.setActiveProfile(
            UserProfile(id = "test-profile-id", username = "TestUser"),
            rememberDevice = false
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val navHost = activity.supportFragmentManager
                    .findFragmentById(R.id.nav_host_fragment_content_main) as NavHostFragment
                val navController = navHost.navController
                val bottomNav = activity.findViewById<BottomNavigationView>(R.id.bottom_nav)
                val divider = activity.findViewById<View>(R.id.bottom_nav_divider)

                // Start destination (passcodeAuthFragment) hides BottomNavigationView and its divider
                assertEquals(View.GONE, bottomNav.visibility)
                assertEquals(View.GONE, divider.visibility)
                assertEquals(3, bottomNav.menu.size())

                // Profile setup hides BottomNavigationView and its divider
                navController.navigate(R.id.action_passcodeAuthFragment_to_profileSetupFragment)
                assertEquals(View.GONE, bottomNav.visibility)
                assertEquals(View.GONE, divider.visibility)

                // Post-auth landing on Calendar / Notes shows BottomNavigationView and divider
                navController.navigate(R.id.action_profileSetupFragment_to_calendarFragment)
                assertEquals(R.id.calendarFragment, navController.currentDestination?.id)
                assertEquals(View.VISIBLE, bottomNav.visibility)
                assertEquals(View.VISIBLE, divider.visibility)

                // Switching tabs via BottomNavigationView routes cleanly and keeps bar visible
                bottomNav.selectedItemId = R.id.dashboardFragment
                assertEquals(R.id.dashboardFragment, navController.currentDestination?.id)
                assertEquals(View.VISIBLE, bottomNav.visibility)
                assertEquals(View.VISIBLE, divider.visibility)

                bottomNav.selectedItemId = R.id.settingsFragment
                assertEquals(R.id.settingsFragment, navController.currentDestination?.id)
                assertEquals(View.VISIBLE, bottomNav.visibility)
                assertEquals(View.VISIBLE, divider.visibility)

                bottomNav.selectedItemId = R.id.calendarFragment
                assertEquals(R.id.calendarFragment, navController.currentDestination?.id)
                assertEquals(View.VISIBLE, bottomNav.visibility)
                assertEquals(View.VISIBLE, divider.visibility)

                // Recipe list and builder destinations hide BottomNavigationView and divider
                navController.navigate(
                    R.id.recipeListFragment,
                    Bundle().apply { putString("activeDate", "2026-11-27") }
                )
                assertEquals(View.GONE, bottomNav.visibility)
                assertEquals(View.GONE, divider.visibility)

                navController.navigate(R.id.action_recipeListFragment_to_recipeBuilderFragment)
                assertEquals(View.GONE, bottomNav.visibility)
                assertEquals(View.GONE, divider.visibility)
            }
        }
    }
}
