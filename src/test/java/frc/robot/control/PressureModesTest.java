package frc.robot.control;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class PressureModesTest {
    private CannonController cannon() {
        return new CannonController(true, 360, 1, 0.2, 2, 0.25,
                new CannonController.PressureSettings(true, 80, 100, 5, 110, 3, 0.2, 3, 1, 0.1));
    }

    private void ready(CannonController c) {
        assertTrue(c.requestPressureFill(0, CannonController.FillPreset.SHORT, 0));
        c.update(0.1, 0, 80, true);
        assertEquals(0, c.getFillOutput());
        assertEquals(CannonController.State.SETTLING, c.getState());
        c.update(0.31, 0, 80, true);
        assertEquals(CannonController.State.FILLED, c.getState());
    }

    @Test void manualIsDefaultAndSelectingAutoDoesNotStartFill() {
        var c = cannon();
        assertEquals(CannonController.Mode.MANUAL, c.getMode());
        assertTrue(c.selectMode(CannonController.Mode.AUTO));
        assertEquals(0, c.getFillOutput());
        assertEquals(CannonController.State.EMPTY, c.getState());
    }

    @Test void manualFillCutsOffAtTargetAndNotifiesOnlyAfterSettling() {
        var c = cannon();
        c.requestPressureFill(0, CannonController.FillPreset.SHORT, 0);
        c.update(0.1, 0, 79, true);
        assertEquals(1, c.getFillOutput());
        assertEquals(0, c.getReadySequence());
        c.update(0.2, 0, 80, true);
        assertEquals(0, c.getFillOutput());
        assertEquals(0, c.getReadySequence());
        c.update(0.41, 0, 81, true);
        assertEquals(CannonController.State.FILLED, c.getState());
        assertEquals(1, c.getReadySequence());
        c.update(0.5, 0, 80, true);
        assertEquals(1, c.getReadySequence());
    }

    @Test void longPresetUsesDifferentCalibratedPressure() {
        var c = cannon();
        c.requestPressureFill(0, CannonController.FillPreset.LONG, 0);
        c.update(0.1, 0, 80, true);
        assertEquals(1, c.getFillOutput());
        c.update(0.2, 0, 100, true);
        assertEquals(0, c.getFillOutput());
        c.update(0.41, 0, 100, true);
        assertEquals(CannonController.State.FILLED, c.getState());
    }

    @Test void manualDoesNotRefillAfterConfirmedShot() {
        var c = cannon();
        ready(c);
        c.requestFire(0.4, 0, 80);
        c.update(0.5, 360, 0, true);
        assertEquals(0, c.getFillOutput());
        assertEquals(0, c.getFireOutput());
        c.update(0.61, 360, 0, true);
        assertEquals(CannonController.State.EMPTY, c.getState());
        assertEquals(0, c.getFillOutput());
    }

    @Test void autoRefillsOnlyAfterFullTurnAndStableEmptyPressure() {
        var c = cannon();
        c.selectMode(CannonController.Mode.AUTO);
        ready(c);
        c.requestFire(0.4, 0, 80);
        c.update(0.45, 90, 0, true);
        assertEquals(0, c.getFillOutput());
        c.update(0.5, 360, 0, true);
        assertEquals(0, c.getFireOutput());
        assertEquals(0, c.getFillOutput());
        c.update(0.56, 360, 0, true);
        assertEquals(0, c.getFillOutput());
        c.update(0.61, 360, 0, true);
        assertEquals(1, c.getFillOutput());
        c.update(0.7, 360, 80, true);
        assertEquals(0, c.getFillOutput());
        c.update(0.91, 360, 80, true);
        assertEquals(CannonController.State.FILLED, c.getState());
        assertEquals(2, c.getReadySequence());
        assertEquals(0, c.getFireOutput());
    }

    @Test void emptyPressureAloneCannotRefillBeforeTriggerFinishes() {
        var c = cannon();
        c.selectMode(CannonController.Mode.AUTO);
        ready(c);
        c.requestFire(0.4, 0, 80);
        c.update(0.5, 40, 0, true);
        c.update(0.6, 60, 0, true);
        assertEquals(0, c.getFillOutput());
        assertEquals(CannonController.State.FIRING, c.getState());
    }

    @Test void absentDischargeFaultsWithoutRefill() {
        var c = cannon();
        c.selectMode(CannonController.Mode.AUTO);
        ready(c);
        c.requestFire(0.4, 0, 80);
        c.update(0.5, 360, 70, true);
        c.update(1.51, 360, 70, true);
        assertEquals(CannonController.State.FAULT, c.getState());
        assertEquals(0, c.getFillOutput());
    }

    @Test void briefEmptyReadingMustNotCountAsStableDischarge() {
        var c = cannon();
        c.selectMode(CannonController.Mode.AUTO);
        ready(c);
        c.requestFire(0.4, 0, 80);
        c.update(0.5, 360, 0, true);
        c.update(0.55, 360, 20, true);
        c.update(0.7, 360, 0, true);
        assertEquals(0, c.getFillOutput());
        c.update(0.81, 360, 0, true);
        assertEquals(1, c.getFillOutput());
    }

    @Test void autoRemembersLongPreset() {
        var c = cannon();
        c.selectMode(CannonController.Mode.AUTO);
        c.requestPressureFill(0, CannonController.FillPreset.LONG, 0);
        c.update(0.1, 0, 100, true);
        c.update(0.31, 0, 100, true);
        c.requestFire(0.4, 0, 100);
        c.update(0.5, 360, 0, true);
        c.update(0.61, 360, 0, true);
        c.update(0.7, 360, 80, true);
        assertEquals(1, c.getFillOutput());
    }

    @Test void sensorFaultAndOverpressureStopAllOutputs() {
        for (double pressure : new double[] {Double.NaN, Double.POSITIVE_INFINITY, -1, 111}) {
            var c = cannon();
            c.requestPressureFill(0, CannonController.FillPreset.SHORT, 0);
            c.update(0.1, 0, pressure, true);
            assertEquals(CannonController.State.FAULT, c.getState());
            assertEquals(0, c.getFillOutput());
            assertEquals(0, c.getFireOutput());
        }
    }

    @Test void failedFillTimesOutWithoutAutomaticRetry() {
        var c = cannon();
        c.selectMode(CannonController.Mode.AUTO);
        c.requestPressureFill(0, CannonController.FillPreset.SHORT, 0);
        c.update(3, 0, 20, true);
        c.update(4, 0, 20, true);
        assertEquals(CannonController.State.FAULT, c.getState());
        assertEquals(0, c.getFillOutput());
        assertFalse(c.requestPressureFill(4, CannonController.FillPreset.SHORT, 0));
    }

    @Test void pressureOutsideReadyBandFaultsInsteadOfToppingOff() {
        var c = cannon();
        ready(c);
        c.selectMode(CannonController.Mode.AUTO);
        c.update(0.4, 0, 75, true);
        assertEquals(CannonController.State.FAULT, c.getState());
        assertEquals(0, c.getFillOutput());
        assertFalse(c.requestFire(0.5, 0, 75));
    }

    @Test void unsettledPressureCannotSignalReady() {
        var c = cannon();
        c.requestPressureFill(0, CannonController.FillPreset.SHORT, 0);
        c.update(0.1, 0, 80, true);
        c.update(0.2, 0, 70, true);
        assertEquals(CannonController.State.FAULT, c.getState());
        assertEquals(0, c.getReadySequence());
    }

    @Test void modeCannotChangeWhileBusyOrFaulted() {
        var c = cannon();
        c.requestPressureFill(0, CannonController.FillPreset.SHORT, 0);
        assertFalse(c.selectMode(CannonController.Mode.AUTO));
        c.update(0.1, 0, Double.NaN, true);
        assertFalse(c.selectMode(CannonController.Mode.AUTO));
    }

    @Test void disableStopsSequenceAndReturnsToManualWithoutRestart() {
        var c = cannon();
        c.selectMode(CannonController.Mode.AUTO);
        ready(c);
        c.requestFire(0.4, 0, 80);
        c.update(0.5, 360, 0, true);
        c.update(0.55, 360, 0, false);
        c.update(1, 360, 0, true);
        assertEquals(CannonController.Mode.MANUAL, c.getMode());
        assertEquals(0, c.getFillOutput());
    }

    @Test void unverifiedSensorHasNoTimedFallback() {
        var c = new CannonController(true, 360, 1, 0.2, 2, 0.25,
                new CannonController.PressureSettings(false, 80, 100, 5, 110, 3, 0.2, 3, 1, 0.1));
        assertFalse(c.requestPressureFill(0, CannonController.FillPreset.SHORT, 0));
        assertFalse(c.requestFill(0, 1));
        assertFalse(c.selectMode(CannonController.Mode.AUTO));
        assertEquals(0, c.getFillOutput());
    }

    @Test void currentPressureIsCheckedAgainAtFireRequest() {
        var c = cannon();
        ready(c);
        assertFalse(c.requestFire(0.4, 0, Double.NaN));
        assertEquals(0, c.getFireOutput());
        assertEquals(CannonController.State.FAULT, c.getState());
    }

    @Test void emptyConfirmationMustRunAfterTriggerStops() {
        var c = cannon();
        c.selectMode(CannonController.Mode.AUTO);
        ready(c);
        c.requestFire(0.4, 0, 80);
        c.update(0.45, 90, 0, true);
        c.update(0.65, 360, 0, true);
        c.update(0.67, 360, 0, true);
        assertEquals(0, c.getFillOutput());
        c.update(0.76, 360, 0, true);
        assertEquals(1, c.getFillOutput());
    }

    @Test void stoppedTriggerDriftOrInvalidEncoderBlocksAutomaticRefill() {
        for (double count : new double[] {370, 350, Double.NaN}) {
            var c = cannon();
            c.selectMode(CannonController.Mode.AUTO);
            ready(c);
            c.requestFire(0.4, 0, 80);
            c.update(0.5, 360, 0, true);
            c.update(0.61, count, 0, true);
            assertEquals(CannonController.State.FAULT, c.getState());
            assertEquals(0, c.getFillOutput());
        }
    }

    @Test void triggerDriftDuringRefillClosesTheValve() {
        var c = cannon();
        c.selectMode(CannonController.Mode.AUTO);
        ready(c);
        c.requestFire(0.4, 0, 80);
        c.update(0.5, 360, 0, true);
        c.update(0.61, 360, 0, true);
        assertEquals(1, c.getFillOutput());
        c.update(0.7, 370, 20, true);
        assertEquals(CannonController.State.FAULT, c.getState());
        assertEquals(0, c.getFillOutput());
    }

    @Test void encoderOvershootCannotBeAcceptedAsAClosedTrigger() {
        var c = cannon();
        c.selectMode(CannonController.Mode.AUTO);
        ready(c);
        c.requestFire(0.4, 0, 80);
        c.update(0.5, 380, 0, true);
        assertEquals(CannonController.State.FAULT, c.getState());
        assertEquals(0, c.getFillOutput());
    }

    @Test void missingFiringCalibrationCannotProduceReadyNotification() {
        var c = new CannonController(true, 0, 1, 0.2, 2, 0.25,
                new CannonController.PressureSettings(true, 80, 100, 5, 110, 3, 0.2, 3, 1, 0.1));
        c.requestPressureFill(0, CannonController.FillPreset.SHORT, 0);
        c.update(0.1, 0, 80, true);
        c.update(0.31, 0, 80, true);
        assertEquals(0, c.getReadySequence());
        assertFalse(c.requestFire(0.4, 0, 80));
    }

    @Test void fractionalPg71FullTurnAcceptsNextWholeCountButRejectsOvershoot() {
        for (int direction : new int[] {1, -1}) {
            for (int travel : new int[] {499, 502}) {
                var c = new CannonController(true, 7.0 * 226233.0 / 3179.0,
                        direction, 0.1, 2, 0.25,
                        new CannonController.PressureSettings(true, 80, 100, 5, 110, 3, 0.2, 3, 1, 0.1));
                ready(c);
                assertTrue(c.requestFire(0.4, 4466, 80));
                c.update(0.5, 4466 + direction * 250, 0, true);
                assertEquals(CannonController.State.FIRING, c.getState());
                c.update(0.6, 4466 + direction * travel, 0, true);
                assertEquals(0, c.getFireOutput());
                assertEquals(0, c.getFillOutput());
                assertEquals(travel == 499 ? CannonController.State.VERIFYING_DISCHARGE
                        : CannonController.State.FAULT, c.getState());
            }
        }
    }
}
