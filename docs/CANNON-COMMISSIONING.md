# Cannon commissioning: pressure modes and controller feedback

## Status and inhibit gates
This feature branch includes the original firing/elevation fixes plus Manual/Auto pressure-controlled refill.
Production fill/fire remain inhibited: CANNON_HARDWARE_VERIFIED=false, PRESSURE_SENSOR_VERIFIED=false,
TRIGGER_COUNTS_PER_REVOLUTION=0, and all operating pressure targets/maximums are zero (unconfigured).
There is no silent timed fallback. The old timed API remains only for regression/simulation compatibility.

## Operator controller 1
- Y/A held: raise/lower. Both/neither: stop. No installed travel-limit feedback is represented.
- X: request SHORT calibrated-pressure preset; B: request LONG preset.
- Left trigger held, then right trigger pressed: one encoder-measured full-turn shot. Releasing does not cancel it.
- D-pad Left: select Manual. Right: select Auto. Initial fill always requires X/B. Mode changes during a cycle/fault are rejected.
- Back: stop fill/fire, return to Manual, cancel ready rumble. Back does not stop swerve/elevation or vent the chamber.
- Two short rumble pulses: settled pressure in the selected target band AND configured firing calibration are ready.
- Start, bumpers, sticks/clicks and D-pad Up/Down have no cannon function.
- After enable/reconnect, release X/B/Y/A, both triggers and the D-pad before using cannon controls.

## Manual and Auto sequences
Both modes start filling on X/B. Filling closes at the selected target, then the controller verifies settled pressure within the configured tolerance before notifying ready.
Manual waits for another X/B press after a confirmed shot.
Auto remembers the last accepted preset. After the trigger full-turn, it requires stable low chamber pressure for EMPTY_CONFIRM_SECONDS AFTER motor completion, then refills once to that preset.
A fresh armed right-trigger press is required for EVERY shot. Holding fire across refill never shoots again.
Auto never tops off a drifting ready chamber, retries a fault, fills on mode selection, or resumes after disable/reconnect.
Back, command cancellation, disable and Operator disconnect stop outputs and return to Manual.
Incomplete firing/discharge latches a fault. There is no button to clear it and immediately refill.

## Physical hardware checks before enabling
Provisional roles copied from the OLD ACTIVE Cannon.java:
- TalonSRX CAN15: elevation
- TalonSRX CAN16: electrical filling device
- TalonSRX CAN20: trigger motor
- roboRIO DIO0/1: trigger encoder
- roboRIO analog0: proposed pressure signal; verify availability/wiring before use

With gas isolated and chamber depressurized, identify loads, electrical ratings, motor direction and valve behavior. Verify that removing fill power closes the fill path and that the required full-turn leaves the discharge mechanism closed.
Confirm that the mechanical trigger is in its known starting position. An incremental encoder does not prove absolute home after restart.

## Ordered FUSCH sensor
Nominal conversion: 0.5V=0 PSI; 4.5V=200 PSI. POWER IT FROM THE APPROPRIATE 5V SUPPLY; confirm connector pinout.
PRESSURE_ZERO_VOLTS / PRESSURE_FULL_VOLTS / PRESSURE_FULL_SCALE_PSI are calibratable endpoints.
The code rejects non-finite/out-of-range signals; a plausibly stuck sensor cannot be identified reliably by one analog reading alone.
Install on the regulated firing chamber within the working-pressure rating, with compatible fittings and gas. Retain the mechanical regulator, gauge and pressure relief.
Verify readings against a trusted gauge at several pressures before PRESSURE_SENSOR_VERIFIED is set true.

## Settings requiring physical calibration
No value below is an approved firing pressure:
- SHORT_TARGET_PSI and LONG_TARGET_PSI: choose validated shot pressures, with LONG >= SHORT.
- EMPTY_THRESHOLD_PSI: low enough to establish chamber discharge, accounting for measurement error.
- MAXIMUM_PRESSURE_PSI: independent software cutoff below the equipment's validated limit.
- PRESSURE_TOLERANCE_PSI / PRESSURE_SETTLE_SECONDS: validated ready range and settling duration.
- FILL_TIMEOUT_SECONDS / DISCHARGE_TIMEOUT_SECONDS / EMPTY_CONFIRM_SECONDS: validated bounded operation.
- TRIGGER_COUNTS_PER_REVOLUTION: measured decoded Encoder.get() counts for one actual trigger revolution, including gearing.
- TRIGGER_ENCODER_DIRECTION: +1 or -1.
- TRIGGER_OUTPUT / TRIGGER_TIMEOUT_SECONDS / TRIGGER_STALL_SECONDS: validate with the depressurized mechanism.
- TRIGGER_STOP_TOLERANCE_COUNTS: strict initial setting 1 count; establish an allowable position tolerance mechanically.

Firing stops at the full-turn threshold. Overshoot or subsequent encoder drift outside the stopped-position tolerance faults and blocks/closes refill. Position remains monitored after a completed shot through discharge, idle, filling, settling and ready.
Threshold control and encoder position do not prove physical valve sealing; validate repeatability, inertia/coast, linkage motion and closed state.

## Fault and restart procedure
Invalid pressure, overpressure, pressure leaving the ready band, fill/discharge timeout, stalled/wrong-direction encoder, and terminal-position drift stop outputs and latch a fault.
Isolate gas, depressurize, inspect and re-index the trigger as needed, then restart robot code. The restart defaults to Manual and does not refill.
Stopping does not vent the chamber. Establish actual pressure before loading/servicing.
Use a controlled test area for pressure trials; desktop tests do not establish mechanical or pneumatic performance.

## School test sequence
1. Verify IDs, zero-output behavior and encoder calibration depressurized.
2. Verify sensor conversion with the gauge; configure measured thresholds and time limits.
3. Test Manual short/long target cutoff, settling, two pulses and no automatic refill.
4. Test Auto: first fill button, deliberate shot, terminal position/empty confirmation, one refill, two pulses, fresh press required.
5. Test Back, cancellation, disable/reconnect and held controls. Confirm no automatic restart.
6. Test simulated faults before attempting controlled physical fault scenarios.
7. Verify elevation direction, all button overlap/release orders, travel boundaries, wiring and binding.
8. Rehearse Driver/Operator operation and preserve a rollback build.

## Desktop verification
Run .\gradlew.bat build --console=plain.
The suite includes legacy regressions, real WPILib scheduler/Xbox input tests, pressure and mode sequencing, ready rumble,
calibration gates, stationary-trigger checks, faults, cancellation and reconnect behavior.

## Lab findings - December 17, 2026

Physical wiring: CAN 20 drives the trigger cam; CAN 16 controls gas fill; CAN 15 controls elevation. Encoder channels are roboRIO DIO 0/1. The PG71 am-0939 ratio is 226233/3179:1 with seven motor encoder pulses per revolution, giving 498.15382195659 Encoder.get() counts per cam revolution when directly coupled. One shot now requests a full revolution. A count delta does not establish absolute HOME: physically align HOME before commissioning. Trigger output is 10%, the tested motion level; timeout and stopping tolerance still need dry validation. Normal hardware/sensor verification gates remain false.

For pressure calibration, build/deploy with the robot disabled and leave verification gates false. The dashboard Cannon subsystem exposes Pressure Sensor Volts and Pressure PSI even while disabled. Start with supply isolated, chamber vented and mechanical gauge at zero; record volts (nominally 0.5 V). Verify wiring/analog port and compare further points against a trusted gauge under the lab's approved pressure procedure. Do not spoof pressure or enable automatic fill to obtain calibration readings. Nominal 0.5/4.5 V endpoints are not a measured calibration.
