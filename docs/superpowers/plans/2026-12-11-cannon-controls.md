# Cannon controls implementation plan

> **For agentic workers:** Execute inline with superpowers:executing-plans. The user requested edits in this checkout and a new branch.

**Goal:** Restore the old cannon's hardware roles and Operator controls, replace held-button firing with a bounded encoder cycle, and fix elevation direction changes.
**Architecture:** A hardware-independent CannonController owns timed fill and firing states. CannonUtil adapts the TalonSRX devices, DIO encoder, enabled state, and dashboard. A default elevation command continuously resolves both buttons.
**Tech Stack:** Existing Java 17, WPILib 2026.2.1, Phoenix 5/6, JUnit 5.
**Spec:** User requests in this chat, including confirmation that items 1/2 mean 180-degree firing and elevation fixes.

## Constraints and decisions
- Work in C:/dev/PiersonRobotics/Swerve2026-NEW on codex/cannon-controls-and-elevation; preserve swerve configuration.
- Provisional old active mapping: elevation CAN15, fill CAN20, trigger CAN16.
- Driver controller 0 unchanged. Operator 1: Y/A elevation, X/B short/long fill, left trigger arm plus right trigger press to fire, Back stop.
- No pressure sensing, automatic refill, or ready rumble in this stage. Timed fill completion is not proof of PSI.
- Hardware verification defaults false, inhibiting fill/fire. Encoder counts per trigger revolution default 0, independently inhibiting fire. Do not guess calibration.
- Short/long fill durations 1.0/1.5 seconds from old active code, subject to physical calibration.
- Fire once by signed encoder delta of half a trigger revolution; ignore requests while busy; stop on completion, timeout, stall, wrong direction, invalid readings, cancellation, loss of teleop, or Operator disconnect.
- Interrupted/incomplete firing latches a fault until restart and physical inspection/re-indexing. Filling never follows a fault.
- Both/neither elevation buttons stops; releasing one while the other remains held immediately follows the remaining button.
- No push, merge, or deploy.

## Review focus
- Holding/repressing fire never resets an active target.
- Disable/disconnect discards timed readiness; re-enable never resumes an operation.
- Encoder failures stop motion rather than permitting continuous firing.
- Competing fill requests cannot extend the timer.
- Simultaneous elevation buttons and interruption always stop.

## Tasks
- [x] 1. Add behavioral tests for the controller: fill bounds, busy requests, calibration gates, relative half turn, repeat attempts, faults, disable and abort. Observe RED, implement controller, observe GREEN.
- [x] 2. Add elevation tests covering overlap/release, disconnected/disabled input, interruption. Observe RED, implement default command and output adapter, observe GREEN.
- [x] 3. Integrate corrected hardware IDs and Operator bindings, remove obsolete state/command implementation, add initialized dashboard state and stop lifecycle.
- [x] 4. Build and run full suite; review diff and targeted behavioral coverage. Document school-side commissioning gates and controls.

## Execution record
- Clean branch created before edits. Baseline gradlew test successful; no pre-existing test sources.
- Ruling: edit in the user-named checkout on the requested feature branch; no additional worktree.
- Ruling: user authorized starting the previously discussed firing/elevation changes; execute here and leave physical calibration blocked rather than requesting unknown hardware details again.

- Task 1 complete: initial tests demonstrated missing controller API; controller implemented and suite passed. Later behavioral RED/GREEN reproduced and fixed reversal after forward progress for both encoder directions.
- Task 2 complete: elevation command/output seam missing in initial RED; implemented and overlap, remaining-button, inactive-Operator, and interruption tests passed.
- Task 3 complete: corrected IDs, explicit calibration gates, OperatorControls binding extraction, lifecycle stops and initialized dashboard state. Removed obsolete OperateShooter/RobotStates.
- Task 4 complete: full build and 41 tests pass. Independent review findings reproduced and fixed: signed reversal, scheduler cancellation, and held controls after reconnect. Integration tests use actual WPILib scheduler and XboxControllerSim; full disconnect removes axes, buttons AND POVs.
- Ruling: persistent cycle commands reject incoming requests; Back uses a requirement-free stop to stay available. Canceling the active command stops its outputs.
- Ruling: preserve the user's feature branch locally; do not merge, push or deploy. Physical encoder, wiring, fill calibration and elevation travel tests remain commissioning requirements.
- Known limitations: threshold stopping needs physical overshoot/repeatability validation; no absolute homing, pressure feedback, refill modes, haptics or travel-limit sensors. Existing autonomous schedule() deprecation remains. Disconnect tests intentionally exercise unavailable joystick inputs and can emit a warning.
