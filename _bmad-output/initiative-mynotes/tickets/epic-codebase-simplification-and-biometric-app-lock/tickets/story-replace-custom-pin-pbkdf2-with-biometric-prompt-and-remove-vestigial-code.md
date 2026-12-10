---
id: 2
type: story
title: "Replace Custom PIN/PBKDF2 with BiometricPrompt & Remove Vestigial Code"
parent: epic-codebase-simplification-and-biometric-app-lock
covers: [E06-REQ-03, E06-REQ-04, E06-REQ-05, E06-REQ-06]
okrs: []
invariants: [INV-1, INV-2, INV-3, INV-4]
context:
  - docs/codebase-simplification-plan.md
  - _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md
  - _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md
after: [1]
refined: true
hitl: true
risk: high
---

# Replace Custom PIN/PBKDF2 with BiometricPrompt & Remove Vestigial Code

## Description

Replace the custom 4-digit PIN keypad, PBKDF2 hashing, and lockout tracker with Settings-configurable AndroidX `BiometricPrompt` (`BIOMETRIC_WEAK | DEVICE_CREDENTIAL`), delete 16 obsolete Kotlin files and 7 XML/drawable files, and remove dead repository/DAO/ViewModel methods. A person verifies the interactive `BiometricPrompt` flows on a physical Android 15+ device.

## Requirements

- **E06-REQ-03 — BiometricPrompt App Lock:** WHEN App Lock is enabled, `PasscodeAuthFragment` shall authenticate via `BiometricPrompt` (`BIOMETRIC_WEAK | DEVICE_CREDENTIAL`) with a minimal centered `Unlock` screen.
- **E06-REQ-04 — Self-Healing Credential Fallback:** IF `BiometricManager.canAuthenticate` does not return `BIOMETRIC_SUCCESS` on unlock, THEN `PasscodeAuthViewModel` shall disable App Lock and emit `Authenticated`.
- **E06-REQ-05 — Settings Biometric Toggle:** `SettingsFragment` shall require `BIOMETRIC_SUCCESS` to enable App Lock and confirm via `BiometricPrompt` to disable App Lock.
- **E06-REQ-06 — Vestigial Auth & Legacy Removal:** The codebase shall delete the 16 obsolete Kotlin files, 7 XML/drawable files, `profileSetupFragment` nav route, and dead DAO/repository/ViewModel methods.

## Invariants & Boundaries

- Binding invariants: `INV-1` (Room v5 Schema Compatibility), `INV-2` (Pure Kotlin Domain), `INV-3` (Single DI Root & FTS5 Driver), `INV-4` (No Automated Emulator Runs)
- Must not change: `UserProfileEntity.passcodeHash` column default (`""`) in Room v5 schema, `warmResumeLockGate` SAF exemption, and `Back` minimizing task on lock screen.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E06-REQ-03 | Cold start / warm resume with App Lock ON | `PasscodeAuthFragment` shows `Unlock` button and launches `BiometricPrompt`; Back minimizes app | Manual physical-device test |
| E06-REQ-04 | OS screen lock removed while App Lock ON | `onDeviceSecurityUnavailable()` disables App Lock and navigates to Calendar | JVM unit test (`PasscodeAuthViewModelTest`) |
| E06-REQ-05 | Toggle App Lock `OFF -> ON` and `ON -> OFF` in Settings | `OFF -> ON` requires enrolled OS lock; `ON -> OFF` requires `BiometricPrompt` success | Manual physical-device test |
| E06-REQ-06 | Delete 16 Kotlin + 7 XML/drawable files and update `AppModule.kt` / `MainActivityBottomNavTest.kt` | Zero unresolved references; JVM tests and both APKs compile | `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` |

Verify: `./gradlew testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` passes, and physical-device manual checklist items 2–5 in `docs/codebase-simplification-plan.md` pass.

## References

- parent — _bmad-output/initiative-mynotes/tickets/epic-codebase-simplification-and-biometric-app-lock/epic-codebase-simplification-and-biometric-app-lock.md, section Requirements
- simplification-plan — docs/codebase-simplification-plan.md, section Phase 2
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md, section AD-13
- design — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/DESIGN.md, section 8. App Lock Screen
- experience — _bmad-output/initiative-mynotes/ux-MyFoodTracker-2026-09-06/EXPERIENCE.md, section Flow 7

## Notes

- High risk reason: replaces the entire app authentication gate and deletes 23 files across auth, navigation, DI, and DAOs. Check beyond criteria: verify `warmResumeLockGate.onExternalPickerLaunched()` prevents OEM `BiometricPrompt` activities from bouncing to `PasscodeAuthFragment` mid-confirmation on physical hardware.
