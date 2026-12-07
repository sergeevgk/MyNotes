---
type: epic
title: "Authentication & Transition Performance Hardening"
parent: initiative-mynotes
covers: [R15]
status: done
risk: low
---

# Authentication & Transition Performance Hardening

## Description

Eliminate main-thread PBKDF2 passcode hashing stutter during authentication and unlock navigation so transitions run smoothly at 60fps (`0ms` main-thread blocking).

## Outcome

Submitting or verifying a 4-digit PIN executes PBKDF2 hashing off the Android main UI thread so unlocking and navigating to the main screen is instantaneous and stutter-free at 60fps.

## Requirements

- R1 (parent R15): Offload PBKDF2 passcode verification and hashing in `PasscodeAuthViewModel` / `AuthenticateUserUseCase` / `PasscodeHasher` to `Dispatchers.Default` (or `Dispatchers.IO`) so the main thread experiences `0ms` blocking during Jetpack Navigation fragment transactions.

## Constraints

- NFR-2: Zero main-thread blocking from PBKDF2 iterations; 60fps transitions.
- Clean Architecture + MVVM (`AD-1`, `AD-3`, `AD-4`, `AD-6`).

## Done when

- `PasscodeAuthViewModel` executes passcode hashing/verification off the main thread with unit test coverage for both valid and invalid PIN states.

## References

- parent — _bmad-output/initiative-mynotes/initiative-mynotes.md, section Requirements
- architecture — _bmad-output/initiative-mynotes/architecture-MyFoodTracker-2026-09-06/architecture-MyFoodTracker-2026-09-06.md
