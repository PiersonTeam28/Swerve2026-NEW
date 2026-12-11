package frc.robot.control;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ReadyRumbleTest {
    @Test void producesExactlyTwoPulsesAndThenStops() {
        var r = new ReadyRumble();
        assertEquals(0, r.output(0));
        r.start(1);
        assertEquals(0.6, r.output(1.05));
        assertEquals(0, r.output(1.22));
        assertEquals(0.6, r.output(1.35));
        assertEquals(0, r.output(1.5));
        assertEquals(0, r.output(10));
    }
    @Test void cancellationStopsFeedbackImmediately() {
        var r = new ReadyRumble();
        r.start(0);
        r.cancel();
        assertEquals(0, r.output(0.05));
    }
}
