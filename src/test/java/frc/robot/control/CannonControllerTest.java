package frc.robot.control;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class CannonControllerTest {
    private CannonController cannon() {
        return new CannonController(true, 360, 1, 0.2, 2.0, 0.25);
    }

    private void fill(CannonController c) {
        assertTrue(c.requestFill(0, 1));
        c.update(1, 0, true);
        assertEquals(CannonController.State.FILLED, c.getState());
    }

    @Test void fillStopsAtItsDeadline() {
        var c = cannon();
        assertTrue(c.requestFill(0, 1));
        assertEquals(1, c.getFillOutput());
        c.update(0.99, 0, true);
        assertEquals(1, c.getFillOutput());
        c.update(1, 0, true);
        assertEquals(0, c.getFillOutput());
        assertEquals(CannonController.State.FILLED, c.getState());
    }

    @Test void longFillUsesItsOwnDuration() {
        var c = cannon();
        c.requestFill(0, 1.5);
        c.update(1, 0, true);
        assertEquals(1, c.getFillOutput());
        c.update(1.5, 0, true);
        assertEquals(CannonController.State.FILLED, c.getState());
    }

    @Test void repeatedFillCannotExtendOrReplaceAnActiveFill() {
        var c = cannon();
        c.requestFill(0, 1);
        assertFalse(c.requestFill(0.9, 1.5));
        assertFalse(c.requestFire(0.9, 0));
        c.update(1, 0, true);
        assertEquals(CannonController.State.FILLED, c.getState());
    }

    @Test void fireRequiresCompletedFill() {
        var c = cannon();
        assertFalse(c.requestFire(0, 0));
        assertEquals(0, c.getFireOutput());
    }

    @Test void unverifiedHardwareCannotFillOrFire() {
        var c = new CannonController(false, 360, 1, 0.2, 2, 0.25);
        assertFalse(c.requestFill(0, 1));
        assertFalse(c.requestFire(0, 0));
        assertEquals(0, c.getFillOutput());
        assertEquals(0, c.getFireOutput());
        assertFalse(c.getStatus().isEmpty());
    }

    @Test void unknownEncoderCalibrationBlocksFire() {
        var c = new CannonController(true, 0, 1, 0.2, 2, 0.25);
        fill(c);
        assertFalse(c.requestFire(1, 0));
        assertEquals(0, c.getFireOutput());
    }

    @Test void fireStopsAfterRelativeFullTurnAndConsumesFill() {
        var c = cannon();
        fill(c);
        assertTrue(c.requestFire(1, 100));
        assertEquals(0.2, c.getFireOutput());
        c.update(1.1, 459, true);
        assertEquals(0.2, c.getFireOutput());
        c.update(1.2, 460, true);
        assertEquals(0, c.getFireOutput());
        assertEquals(CannonController.State.EMPTY, c.getState());
        assertFalse(c.requestFire(1.3, 460));
    }

    @Test void encoderDirectionCanBeReversed() {
        var c = new CannonController(true, 360, -1, 0.2, 2, 0.25);
        fill(c);
        c.requestFire(1, 100);
        c.update(1.1, -260, true);
        assertEquals(CannonController.State.EMPTY, c.getState());
        assertEquals(0, c.getFireOutput());
    }

    @Test void busyRequestsCannotRestartFireOrOpenFillValve() {
        var c = cannon();
        fill(c);
        c.requestFire(1, 100);
        assertFalse(c.requestFire(1.1, 200));
        assertFalse(c.requestFill(1.1, 1));
        c.update(1.2, 460, true);
        assertEquals(0, c.getFireOutput());
        assertEquals(0, c.getFillOutput());
    }

    @Test void stationaryEncoderLatchesFaultAndPreventsRefill() {
        var c = cannon();
        fill(c);
        c.requestFire(1, 0);
        c.update(1.25, 0, true);
        assertEquals(CannonController.State.FAULT, c.getState());
        assertEquals(0, c.getFireOutput());
        assertFalse(c.requestFill(2, 1));
        assertFalse(c.requestFire(2, 0));
    }

    @Test void movementCannotExtendOverallFireTimeout() {
        var c = cannon();
        fill(c);
        c.requestFire(1, 0);
        for (int i = 1; i <= 20; i++) {
            c.update(1 + i * 0.1, i, true);
        }
        assertEquals(CannonController.State.FAULT, c.getState());
        assertEquals(0, c.getFireOutput());
    }

    @Test void wrongDirectionStopsFire() {
        var c = cannon();
        fill(c);
        c.requestFire(1, 100);
        c.update(1.1, 98, true);
        assertEquals(CannonController.State.FAULT, c.getState());
        assertEquals(0, c.getFireOutput());
    }

    @Test void nonFiniteEncoderReadingStopsFire() {
        var c = cannon();
        fill(c);
        assertFalse(c.requestFire(1, Double.NaN));
        assertEquals(0, c.getFireOutput());
        assertEquals(CannonController.State.FAULT, c.getState());
    }

    @Test void invalidReadingDuringFireStopsMotion() {
        var c = cannon();
        fill(c);
        c.requestFire(1, 0);
        c.update(1.1, Double.POSITIVE_INFINITY, true);
        assertEquals(CannonController.State.FAULT, c.getState());
        assertEquals(0, c.getFireOutput());
    }

    @Test void disableDuringFillStopsAndDoesNotResume() {
        var c = cannon();
        c.requestFill(0, 1);
        c.update(0.5, 0, false);
        assertEquals(CannonController.State.EMPTY, c.getState());
        assertEquals(0, c.getFillOutput());
        c.update(2, 0, true);
        assertEquals(CannonController.State.EMPTY, c.getState());
    }

    @Test void disableDiscardsFilledState() {
        var c = cannon();
        fill(c);
        c.update(1.1, 0, false);
        assertFalse(c.requestFire(1.2, 0));
    }

    @Test void disableDuringFireLatchesFaultRatherThanResuming() {
        var c = cannon();
        fill(c);
        c.requestFire(1, 0);
        c.update(1.1, 20, false);
        c.update(1.2, 30, true);
        assertEquals(CannonController.State.FAULT, c.getState());
        assertEquals(0, c.getFireOutput());
    }

    @Test void abortStopsFillAndInvalidatesReadiness() {
        var c = cannon();
        c.requestFill(0, 1);
        c.abort();
        assertEquals(CannonController.State.EMPTY, c.getState());
        assertEquals(0, c.getFillOutput());
    }

    @Test void abortDuringFireCannotBeClearedByMoreButtonPresses() {
        var c = cannon();
        fill(c);
        c.requestFire(1, 0);
        c.abort();
        c.abort();
        assertEquals(CannonController.State.FAULT, c.getState());
        assertEquals(0, c.getFireOutput());
        assertFalse(c.requestFill(2, 1));
    }

    @Test void invalidFillDurationCannotEnergizeValve() {
        for (double duration : new double[] {0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            var c = cannon();
            assertFalse(c.requestFill(0, duration));
            assertEquals(0, c.getFillOutput());
        }
    }

    @Test void reversalAfterForwardTravelLatchesFaultForEitherPolarity() {
        for (int direction : new int[] {1, -1}) {
            var c = new CannonController(true, 360, direction, 0.2, 2, 0.25);
            fill(c);
            c.requestFire(1, 0);
            c.update(1.05, 100 * direction, true);
            c.update(1.1, 50 * direction, true);
            assertEquals(CannonController.State.FAULT, c.getState());
            assertEquals(0, c.getFireOutput());
        }
    }

    @Test void exactPg71CalibrationDoesNotStopAtHalfTurnOrRoundDown() {
        double revolution = 7.0 * 226233.0 / 3179.0;
        var c = new CannonController(true, revolution, 1, 0.1, 2, 0.25);
        fill(c);
        assertTrue(c.requestFire(1, 4466));
        c.update(1.1, 4716, true); // Past half a turn: keep moving.
        assertEquals(0.1, c.getFireOutput());
        c.update(1.2, 4964, true); // 498 counts is just short of one full turn.
        assertEquals(0.1, c.getFireOutput());
        c.update(1.3, 4965, true);
        assertEquals(0, c.getFireOutput());
        assertEquals(CannonController.State.EMPTY, c.getState());
    }
}
