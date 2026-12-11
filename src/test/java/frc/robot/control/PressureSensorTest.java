package frc.robot.control;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class PressureSensorTest {
    @Test void convertsTheOrderedSensorEndpointsAndIntermediatePressure() {
        assertEquals(0, PressureSensor.toPsi(0.5), 0.001);
        assertEquals(100, PressureSensor.toPsi(2.5), 0.001);
        assertEquals(200, PressureSensor.toPsi(4.5), 0.001);
        assertEquals(120, PressureSensor.toPsi(2.9), 0.001);
    }
    @Test void disconnectedShortedAndNonFiniteSignalsAreInvalid() {
        for (double voltage : new double[] {0, 5, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertTrue(Double.isNaN(PressureSensor.toPsi(voltage)));
        }
    }
}
