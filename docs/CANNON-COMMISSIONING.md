# Cannon controls: local integration and school commissioning

## Current status
This branch restores the old active cannon hardware roles while keeping the new swerve drive.
It implements the original requested single-cycle firing and elevation changes.
Pressure-sensor control, Auto/Manual refill modes, and haptic readiness feedback are a later stage.

Fill/fire are deliberately inhibited by default:
- CANNON_HARDWARE_VERIFIED = false
- TRIGGER_COUNTS_PER_REVOLUTION = 0

These are compile-time settings in Constants.java, not dashboard toggles.
This is a software-tested commissioning candidate, not a physically validated game release.

## Operator controls (controller 1)
| Input | Behavior |
| --- | --- |
| Y held | Raise cannon on CAN 15 |
| A held | Lower cannon on CAN 15 |
| Y and A together, or neither | Stop elevation |
| X press | Request the old short timed fill (1.0 seconds) |
| B press | Request the old long timed fill (1.5 seconds) |
| Hold left trigger, then press right trigger | Request one half-turn firing cycle after a completed fill |
| Back press | Stop the cannon fill/fire outputs; does not stop the drivetrain or elevation |

After enable/reconnect, release X, B, Y, A, and both triggers before operating the cannon. Held controls cannot restart an interrupted operation.
The Driver controller 0 swerve controls are unchanged.
The former Operator right-bumper firing binding has been removed.
Releasing the firing trigger does NOT stop a half-turn cycle; Back or robot disable stops it.
Release and re-press right trigger to make another request.
A request during filling/firing is ignored rather than queued.
The chosen fill timer cannot be extended by repeated button presses.

## Hardware roles to verify with the robot depressurized
| Role | Provisional device |
| --- | --- |
| Elevation motor | TalonSRX CAN 15 |
| Fill valve electrical circuit | TalonSRX CAN 20 |
| Trigger motor | TalonSRX CAN 16 |
| Trigger quadrature encoder | roboRIO DIO 0 and 1 |

These roles come from the ACTIVE Cannon.java in TShirtCannon2026, not its unused CannonUtil/Constants naming.
Before setting CANNON_HARDWARE_VERIFIED true, confirm electrical loads, wiring, voltage/duty-cycle requirements, and that removing fill power physically closes the fill path.
Confirm that zero motor output stops the trigger mechanism and that the mechanism's starting position is correct.
Never infer those physical facts from variable names alone.

## Encoder calibration and firing checks
1. With gas isolated and chamber depressurized, identify exactly which shaft the encoder measures.
2. Measure the change in WPILib Encoder.get() counts for one full revolution of the TRIGGER mechanism (include all gearing). Do not substitute a manufacturer's raw PPR without accounting for decoding.
3. Set TRIGGER_COUNTS_PER_REVOLUTION to that measured positive count. Set TRIGGER_ENCODER_DIRECTION to +1 or -1 so firing motion increases signed progress.
4. Confirm a 180-degree movement is the required complete firing/reset action for this mechanism, from its known starting position.
5. Validate TRIGGER_OUTPUT (initial bench setting 0.2), TRIGGER_TIMEOUT_SECONDS (2.0), and TRIGGER_STALL_SECONDS (0.25). They are provisional commissioning settings.
6. Test multiple starting encoder readings and short/long trigger holds. Confirm one action per request and measure actual stopping angle, inertia/coast, and repeatability. Encoder threshold stopping is not a guarantee of exact mechanical positioning.
7. Confirm failed/no encoder motion, wrong direction, and timeout stop the motor. Never disconnect wiring on an energized mechanism just to test; use controlled simulation first.
8. Test Operator disconnect, robot disable, Back stop, and re-enable without pressure. An incomplete cycle must latch FAULT and never resume automatically.

The controller measures relative movement; an incremental encoder does not prove the absolute trigger/valve home position after restart.
After a firing fault, isolate gas, depressurize, inspect and re-index the trigger, then restart robot code.
There is intentionally no button that clears an incomplete-firing fault and immediately permits another fill.

## Timed filling limitations
The dashboard uses FILLED / "Timed fill complete - pressure unmeasured".
This is elapsed-time bookkeeping, not a PSI measurement and not a claim that the chamber is ready to fire safely.
The old 1.0/1.5 second times and full fill-output command require physical validation.
There is no automatic refill, pressure cutoff, or ready rumble yet.
Disable/disconnect/Back clears software fill readiness but does not vent the chamber.
Before another timed fill after an interruption or restart, physically establish chamber pressure and trigger position; do not blindly add another timed fill to a partly/full chamber.

## Elevation checks
Try Y alone, A alone, both, and both release orders. The remaining held direction should take effect immediately.
Verify connected/disabled transitions, physical direction, travel boundaries, wiring, current draw, and mechanical binding.
There is no installed limit/angle sensor represented in this code; it does not enforce physical travel limits.

## Desktop verification
Run: .\gradlew.bat build --console=plain
Tests cover timed fills, request exclusion, relative half-turn, calibration gates, encoder faults,
timeout, abort/disable behavior, output adapter/arming behavior, and elevation overlap/interruption.
Desktop tests cannot establish pneumatic pressure, valve closure, wiring, mechanical angle, or crowd-use suitability.

