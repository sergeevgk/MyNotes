package com.example.myfoodtracker.presentation.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmResumeLockGateTest {

    @Test
    fun consumeExternalPickerExemption_returnsFalseByDefault() {
        val gate = WarmResumeLockGate()
        assertFalse(gate.consumeExternalPickerExemption())
    }

    @Test
    fun consumeExternalPickerExemption_returnsTrueOnceAfterLaunchAndResets() {
        val gate = WarmResumeLockGate()
        gate.markExternalPickerLaunched()

        assertTrue(gate.consumeExternalPickerExemption())
        assertFalse(gate.consumeExternalPickerExemption())
    }

    @Test
    fun clearExternalPickerExemption_clearsFlag() {
        val gate = WarmResumeLockGate()
        gate.markExternalPickerLaunched()
        gate.clearExternalPickerExemption()

        assertFalse(gate.consumeExternalPickerExemption())
    }
}
