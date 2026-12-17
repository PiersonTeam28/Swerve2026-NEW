package frc.robot.control;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DryEncoderJogTest {
    @Test void mustSeeControlsReleasedBeforeStarting() {
        var j = new DryEncoderJog();
        j.update(0, 0, true, true, true, false);
        assertEquals(0, j.getOutput());
        j.update(0.01, 0, true, false, false, false);
        j.update(0.02, 0, true, true, true, false);
        assertEquals(0.1, j.getOutput());
    }

    @Test void pulseEndsAfterOneTenthSecondAndHoldingDoesNotRepeat() {
        var j = new DryEncoderJog();
        j.update(0, 0, true, false, false, false);
        j.update(1, 0, true, true, true, false);
        j.update(1.11, 10, true, true, true, false);
        assertEquals(0, j.getOutput());
        j.update(2, 10, true, true, true, false);
        assertEquals(0, j.getOutput());
    }

    @Test void releasingEitherControlStopsImmediatelyAndBothMustReleaseBeforeAnotherPulse() {
        var j = new DryEncoderJog();
        j.update(0, 0, true, false, false, false);
        j.update(1, 0, true, true, true, false);
        j.update(1.01, 1, true, true, false, false);
        assertEquals(0, j.getOutput());
        j.update(1.02, 1, true, true, true, false);
        assertEquals(0, j.getOutput());
        j.update(1.03, 1, true, false, false, false);
        j.update(1.04, 1, true, true, true, false);
        assertEquals(0.1, j.getOutput());
    }

    @Test void inactiveOrBackStopCannotEnergizeMotor() {
        for (boolean active : new boolean[] {false, true}) {
            var j = new DryEncoderJog();
            j.update(0, 0, active, false, false, false);
            j.update(1, 0, active, true, true, true);
            assertEquals(0, j.getOutput());
        }
    }

    @Test void disableStopsPulseAndReconnectRequiresRelease() {
        var j = new DryEncoderJog();
        j.update(0, 0, true, false, false, false);
        j.update(1, 0, true, true, true, false);
        j.update(1.01, 1, false, true, true, false);
        assertEquals(0, j.getOutput());
        j.update(2, 1, true, true, true, false);
        assertEquals(0, j.getOutput());
    }

    @Test void noEncoderMotionLatchesAnInspectionStopUntilDisabled() {
        var j = new DryEncoderJog();
        j.update(0, 0, true, false, false, false);
        j.update(1, 0, true, true, true, false);
        j.update(1.11, 0, true, true, true, false);
        assertEquals(0, j.getOutput());
        assertTrue(j.isFaulted());
        j.update(2, 0, true, false, false, false);
        j.update(3, 0, true, true, true, false);
        assertEquals(0, j.getOutput());
    }

    @Test void negativeCountsAreAllowedDuringDirectionCalibration() {
        var j = new DryEncoderJog();
        j.update(0, 0, true, false, false, false);
        j.update(1, 0, true, true, true, false);
        j.update(1.11, -10, true, true, true, false);
        assertFalse(j.isFaulted());
        assertEquals(0, j.getOutput());
    }

    @Test void invalidTimeOrEncoderStopsPulse() {
        var j = new DryEncoderJog();
        j.update(0, 0, true, false, false, false);
        j.update(1, 0, true, true, true, false);
        j.update(1.01, Double.NaN, true, true, true, false);
        assertEquals(0, j.getOutput());
        assertTrue(j.isFaulted());
    }
}
