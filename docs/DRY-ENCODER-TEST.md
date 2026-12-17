# Dry encoder check - gas isolated and chamber depressurized
This is an opt-in Test-mode routine. It does NOT fire a full revolution or use pressure readiness.
Confirm CAN20 output wires lead to the photographed trigger motor before any pulse.
Do not put hands near the cam while robot power is on.

1. Pull the feature branch while robot is disabled. Preserve any local lab edits; do not reset them.
2. In Constants.java set ENABLE_DRY_ENCODER_TEST=true. Leave all hardware/pressure verification flags false and all unmeasured settings unchanged.
3. Build/deploy using the existing lab process. Do not enable yet.
4. Select Driver Station TEST mode. Confirm Operator controller is USB slot1. Release both triggers and all buttons.
5. Enable Test. The routine commands swerve Idle, elevation zero and fill output zero.
6. Hold Operator LEFT TRIGGER, then briefly hold RIGHT BUMPER. One pulse is limited to 10% output for100ms. Release either to stop earlier. Holding cannot repeat.
7. Release BOTH controls. Disable immediately after the first pulse.
8. Read Cannon Dry Test/Encoder Counts, Motor Output and Status. Report whether THIS trigger motor moved, direction and count change before repeating.
9. Back stops and requires disable before another test. Disable/disconnect stops the output and requires controls released after re-enable.
10. No encoder change at pulse completion latches an inspection stop; it may mean low output, mechanical load or a signal problem. Do not increase output or push the cam by hand to bypass it.

The default feature flag is false. Restore false and redeploy after commissioning.
The normal firing sequence targets 360 degrees using 498.15382 counts per revolution. Keep it inhibited until stopping and pressure calibration are verified.
Do not change gas/pressure settings for this test. No pressure-sensor spoofing is used.

