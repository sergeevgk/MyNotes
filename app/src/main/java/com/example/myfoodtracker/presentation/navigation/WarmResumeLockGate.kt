package com.example.myfoodtracker.presentation.navigation

/**
 * Tracks in-flight external system pickers (SAF OpenDocument / CreateDocument,
 * Sharesheet) so returning from them in `MainActivity.onStart()` does not
 * trigger a warm-resume Passcode Lock prompt.
 *
 * Registered as a Koin `single` so the exemption survives Fragment/Activity
 * configuration changes while the system picker is foregrounded.
 */
class WarmResumeLockGate {

    private var externalPickerInFlight: Boolean = false

    fun markExternalPickerLaunched() {
        externalPickerInFlight = true
    }

    fun clearExternalPickerExemption() {
        externalPickerInFlight = false
    }

    fun consumeExternalPickerExemption(): Boolean {
        val exempt = externalPickerInFlight
        externalPickerInFlight = false
        return exempt
    }
}
