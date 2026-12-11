package frc.robot.commands;

import static org.junit.jupiter.api.Assertions.*;
import edu.wpi.first.hal.HAL;
import edu.wpi.first.wpilibj2.command.CommandScheduler;
import frc.robot.subsystems.ElevatorUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class OperateElevatorTest {
    @BeforeAll static void initializeHal() { assertTrue(HAL.initialize(500, 0)); }
    @AfterEach void cleanup() { CommandScheduler.getInstance().unregisterAllSubsystems(); }

    @Test void oppositeButtonsStopThenRemainingButtonMovesImmediately() {
        double[] output = {0};
        boolean[] buttons = {true, false};
        var elevator = new ElevatorUtil(value -> output[0] = value);
        var command = new OperateElevator(elevator, () -> buttons[0], () -> buttons[1], () -> true);
        command.execute();
        assertEquals(1, output[0]);
        buttons[1] = true;
        command.execute();
        assertEquals(0, output[0]);
        buttons[0] = false;
        command.execute();
        assertEquals(-1, output[0]);
        buttons[1] = false;
        command.execute();
        assertEquals(0, output[0]);
    }

    @Test void releasingDownWhileUpRemainsHeldResumesUp() {
        double[] output = {0};
        boolean[] buttons = {true, true};
        var elevator = new ElevatorUtil(value -> output[0] = value);
        var command = new OperateElevator(elevator, () -> buttons[0], () -> buttons[1], () -> true);
        command.execute();
        assertEquals(0, output[0]);
        buttons[1] = false;
        command.execute();
        assertEquals(1, output[0]);
    }

    @Test void lossOfActiveOperatorStopsAnAlreadyMovingElevator() {
        double[] output = {0};
        boolean[] active = {true};
        var elevator = new ElevatorUtil(value -> output[0] = value);
        var command = new OperateElevator(elevator, () -> true, () -> false, () -> active[0]);
        command.execute();
        assertEquals(1, output[0]);
        active[0] = false;
        command.execute();
        assertEquals(0, output[0]);
    }

    @Test void interruptionStopsMotorWithoutWaitingForButtonRelease() {
        double[] output = {0};
        var elevator = new ElevatorUtil(value -> output[0] = value);
        var command = new OperateElevator(elevator, () -> true, () -> false, () -> true);
        command.execute();
        command.end(true);
        assertEquals(0, output[0]);
    }

    @Test void normalCommandEndAlsoStopsMotor() {
        double[] output = {0};
        var elevator = new ElevatorUtil(value -> output[0] = value);
        var command = new OperateElevator(elevator, () -> false, () -> true, () -> true);
        command.execute();
        assertEquals(-1, output[0]);
        command.end(false);
        assertEquals(0, output[0]);
    }
}
