# Pressure refill modes implementation plan

**Goal:** Add Operator-selected Manual/Auto refill modes, pressure-based filling, two-pulse ready feedback, and a one-page controller reference.
**Approved control choice:** D-pad Left selects Manual; Right selects Auto. Both require an initial fill press. Every shot remains an LT-arm + RT-press action.
**Branch:** Continue codex/cannon-controls-and-elevation from 75b1ab9; preserve Driver/swerve controls.

## Design
- Manual is the startup/disable/disconnect/Back-stop mode. Switching modes never energizes a valve; reject switches while an operation is active.
- X requests the short pressure preset, B the long preset. Both targets default to zero (unconfigured); neither uses a guessed operating PSI.
- Auto remembers the last accepted preset. After a completed encoder cycle, require stable pressure below the empty threshold within a timeout; only then start one refill. Manual waits for a fill press after the same discharge verification.
- Filling closes at target, then verifies a settling interval inside the target tolerance before READY and one two-pulse Operator rumble.
- Invalid sensor readings, overpressure, filling/discharge timeouts, pressure leaving the ready band, and existing encoder faults stop outputs and latch a fault. No automatic retries/top-offs.
- Pressure control uses the ordered 0-200 PSI, nominal 0.5-4.5 V sensor via a configurable roboRIO analog channel. Validate/calibrate endpoints and pinout on hardware. No silent timed fallback when pressure hardware is unverified.
- Retain legacy timed controller API/tests for the previous integration's regression coverage, but production config always selects pressure control and defaults inhibited.
- Preserve fresh-press/release-after-reconnect behavior; include D-pad neutral in release-to-rearm.
- Keep the active command alive through discharge verification and automatic refill so cancellation stops the full sequence.
- Document incremental encoder/home and pneumatic assumptions; all hardware/pressure calibration gates remain disabled by default.

## Tasks
- [x] Add failing pressure/mode, voltage conversion, and two-pulse feedback tests.
- [x] Implement pressure state machine and bounded feedback.
- [x] Add failing real-controller integration tests; wire sensor, mode selection, preset fill, dashboard, feedback and cancellation.
- [x] Run all regression tests and build; obtain independent review, fix findings with tests.
- [x] Create controller cheat sheet PDF plus editable source; verify one page and render/inspect.
- [x] Commit locally without pushing or deploying.

## School-side requirements
Confirm analog port and gas compatibility; validate sensor against gauge; configure pressure targets, empty threshold, maximum pressure, timing and stability tolerance; validate motor half-turn and absolute mechanism starting position. No pressure value in this branch is an approved operating pressure.

## Execution record
- Baseline 75b1ab9; all original 41 tests retained and passing.
- New pressure/mode, conversion, haptic and scheduler tests written before implementation; new APIs initially missing as expected. Full suite now 74 tests, zero failures/errors.
- Independent review identified terminal encoder drift and pre-stop empty-time credit; behavioral failing tests reproduced both, then fixes passed. Added overshoot and missing-firing-calibration readiness coverage.
- Stopped trigger encoder position is checked through post-shot discharge/refill/ready. Stopped tolerance is configurable; physical valve closure and initial absolute home still require commissioning.
- Empty confirmation begins at trigger completion. Auto cannot credit low-pressure time accumulated during trigger movement.
- Actual WPILib Xbox/scheduler tests cover explicit D-pad modes, rejected busy switches, first fill, Manual waiting, cancellable Auto refill, both rumble motors and reconnect protection.
- Simulated D-pad explicitly initialized neutral (-1); HAL reset raw zero represents Up and correctly prevents release-to-rearm.
- PDF confirmed one US Letter landscape page and rendered/visually inspected; editable Markdown companion and generation source included.
- Final build succeeds; existing autonomous schedule() deprecation and intentional disconnect-test warning remain unrelated.
- No approved operating PSI was guessed; hardware/sensor verification flags remain false and pressure targets/max remain zero. No push/deploy.
