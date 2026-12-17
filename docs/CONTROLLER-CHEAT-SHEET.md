# Cannon robot controller cheat sheet

Commissioning draft - December 17, 2026. Fill/fire remain inhibited pending verification.

## Driver - controller 0

| Input | Action |
|---|---|
| Left stick | Field-centric driving: forward/back and left/right. |
| Right stick | Left/right turns the robot. Up/down is unused. |
| A - hold | Swerve wheel brake / X-lock. |
| B - hold | Point wheels using left-stick direction. |
| Left bumper | Reset field-centric heading to current orientation. |
| Back / Start | Alone: unused. Test combinations listed below. |
| Other inputs | X/Y alone, right bumper, both triggers, D-pad, both stick clicks and Guide: no robot action. |

## Operator - controller 1

| Input | Action |
|---|---|
| Y / A - hold | Y raises; A lowers. Both or neither stops elevation. |
| X / B - press | X fills to SHORT PSI preset; B fills to LONG PSI preset. |
| Left trigger | Hold to arm the firing request. |
| Right trigger | Press while armed: ONE 360-degree firing cycle. Release does not stop the accepted cycle. |
| D-pad Left | Select MANUAL. Press X/B for each refill. |
| D-pad Right | Select AUTO. First fill needs X/B; after shots it reuses that preset. |
| Back - press | Stop fill/fire, cancel rumble, return to Manual. Does not vent, stop elevation, or stop driving. |
| Other inputs | Start, both bumpers, both sticks/clicks, D-pad Up/Down and Guide: no cannon action. |

## Modes and feedback

Every shot requires LT held then a fresh RT press. Auto requires an initial X/B fill, then verifies the stopped trigger and low pressure before one refill. Manual requires X/B for each refill. Two short Operator pulses mean settled pressure and firing calibration are ready. Mode changes while busy/faulted are rejected. Release cannon controls and D-pad after enable/reconnect. No Driver rumble is configured.

## Driver test-only combinations

Back+Y: dynamic forward; Back+X: dynamic reverse; Start+Y: slow ramp forward; Start+X: slow ramp reverse. Hold to run, release to end. Do not use during games.

## Commissioning

PSI presets are unconfigured. Fill/fire remain inhibited until wiring, encoder, sensor and pressure calibration are verified. Back/disable does not vent. On FAULT, isolate/depressurize and inspect before restarting.
