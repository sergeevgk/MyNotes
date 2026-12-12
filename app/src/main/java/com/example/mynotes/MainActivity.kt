package com.example.mynotes

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.forEach
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavOptions
import androidx.navigation.findNavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import com.example.mynotes.databinding.ActivityMainBinding
import com.example.mynotes.domain.repository.PasscodeLockStore
import com.example.mynotes.domain.repository.SessionRepository
import com.example.mynotes.presentation.navigation.BottomNavVisibility
import com.example.mynotes.presentation.navigation.WarmResumeLockGate
import org.koin.android.ext.android.inject

class MainActivity : AppCompatActivity() {

    private lateinit var appBarConfiguration: AppBarConfiguration
    private lateinit var binding: ActivityMainBinding

    private val passcodeLockStore: PasscodeLockStore by inject()
    private val sessionRepository: SessionRepository by inject()
    private val warmResumeLockGate: WarmResumeLockGate by inject()

    private var wasStopped = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wasStopped = savedInstanceState?.getBoolean(KEY_WAS_STOPPED, false) == true
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            WindowInsetsCompat.Builder(insets)
                .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.NONE)
                .build()
        }
        setSupportActionBar(binding.toolbar)

        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment_content_main) as NavHostFragment
        val navController = navHostFragment.navController

        appBarConfiguration = AppBarConfiguration(BottomNavVisibility.topLevelDestinationIds)
        setupActionBarWithNavController(navController, appBarConfiguration)

        val bottomNav = binding.contentMain.bottomNav
        val bottomNavDivider = binding.contentMain.bottomNavDivider
        // Pop to calendarFragment (the authenticated root tab) rather than the graph startDestination
        // (passcodeAuthFragment), which is popped inclusively after auth.
        bottomNav.setOnItemSelectedListener { item ->
            if (navController.currentDestination?.id == item.itemId) {
                return@setOnItemSelectedListener true
            }
            val options = NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setRestoreState(true)
                .setPopUpTo(R.id.calendarFragment, inclusive = false, saveState = true)
                .build()
            try {
                navController.navigate(item.itemId, null, options)
                true
            } catch (_: IllegalArgumentException) {
                false
            }
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            if (destination.id == R.id.passcodeAuthFragment) {
                supportActionBar?.hide()
            } else {
                supportActionBar?.show()
            }
            val visibility = if (BottomNavVisibility.shouldShowBottomNav(destination.id)) {
                View.VISIBLE
            } else {
                View.GONE
            }
            bottomNav.visibility = visibility
            bottomNavDivider.visibility = visibility
            bottomNav.menu.forEach { item ->
                if (destination.hierarchy.any { it.id == item.itemId }) {
                    item.isChecked = true
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_WAS_STOPPED, wasStopped)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            wasStopped = true
        }
    }

    override fun onStart() {
        super.onStart()
        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment_content_main) as? NavHostFragment
        val navController = navHost?.navController
        val currentDestId = navController?.currentDestination?.id

        if (wasStopped) {
            wasStopped = false
            // Always consume any pending picker exemption so an exemption armed while
            // Passcode Lock was OFF cannot leak and bypass a later lock check.
            val pickerExempt = warmResumeLockGate.consumeExternalPickerExemption()
            if (passcodeLockStore.isPasscodeLockEnabled() &&
                !pickerExempt &&
                currentDestId != null &&
                currentDestId != R.id.passcodeAuthFragment
            ) {
                routeToPasscodeGate(navController, clearSession = true)
                return
            }
        }

        // Process-death recovery: if the nav graph restored directly onto an authenticated
        // destination (e.g. SettingsFragment) with no in-memory session, route through
        // PasscodeAuthFragment (which prompts for PIN when lock is ON, or ensures the
        // implicit local profile when lock is OFF).
        if (currentDestId != null &&
            currentDestId != R.id.passcodeAuthFragment &&
            sessionRepository.getActiveProfile() == null
        ) {
            routeToPasscodeGate(navController, clearSession = false)
        }
    }

    override fun onResume() {
        super.onResume()
        // Clear any leftover exemption from translucent overlays (e.g. Android 10+ Sharesheet)
        // that pause/resume MainActivity without invoking onStop()/onStart().
        warmResumeLockGate.clearExternalPickerExemption()
    }

    private fun routeToPasscodeGate(navController: androidx.navigation.NavController, clearSession: Boolean) {
        if (clearSession) {
            sessionRepository.clearSession()
        }
        val options = NavOptions.Builder()
            .setPopUpTo(R.id.nav_graph, inclusive = true)
            .setLaunchSingleTop(true)
            .build()
        navController.navigate(R.id.passcodeAuthFragment, null, options)
    }

    override fun onSupportNavigateUp(): Boolean {
        val navController = findNavController(R.id.nav_host_fragment_content_main)
        return navController.navigateUp(appBarConfiguration)
                || super.onSupportNavigateUp()
    }

    companion object {
        private const val KEY_WAS_STOPPED = "main_activity_was_stopped"
    }
}
