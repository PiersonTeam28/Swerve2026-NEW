package frc.robot;

import static org.junit.jupiter.api.Assertions.*;
import edu.wpi.first.hal.HAL;
import edu.wpi.first.wpilibj.DriverStation;
import edu.wpi.first.wpilibj.simulation.DriverStationSim;
import edu.wpi.first.wpilibj.simulation.XboxControllerSim;
import edu.wpi.first.wpilibj2.command.CommandScheduler;
import edu.wpi.first.wpilibj2.command.button.CommandXboxController;
import frc.robot.control.CannonController;
import frc.robot.subsystems.CannonUtil;
import frc.robot.subsystems.ElevatorUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OperatorControlsTest {
    private final CommandScheduler scheduler = CommandScheduler.getInstance();
    private XboxControllerSim xbox;
    private CannonController controller;
    private double now;
    private double counts;
    private double fillOutput;
    private double fireOutput;
    private double elevationOutput;

    @BeforeAll static void initializeHal() { assertTrue(HAL.initialize(500, 0)); }

    @BeforeEach void setup() {
        scheduler.cancelAll();
        scheduler.unregisterAllSubsystems();
        scheduler.getDefaultButtonLoop().clear();
        DriverStationSim.resetData();
        DriverStationSim.setDsAttached(true);
        DriverStationSim.setEnabled(true);
        var operator = new CommandXboxController(1);
        xbox = new XboxControllerSim(operator.getHID());
        xbox.setPOV(-1); // Explicit neutral D-pad; HAL reset initializes its raw value to zero.
        controller = new CannonController(true, 360, 1, 0.2, 2, 0.25);
        var cannon = new CannonUtil(controller, () -> now, () -> counts,
                () -> DriverStation.isTeleopEnabled() && DriverStation.isJoystickConnected(1),
                value -> fillOutput = value, value -> fireOutput = value);
        var elevator = new ElevatorUtil(value -> elevationOutput = value);
        OperatorControls.configure(operator, elevator, cannon);
        step();
        step();
    }

    @AfterEach void cleanup() {
        scheduler.cancelAll();
        scheduler.unregisterAllSubsystems();
        scheduler.getDefaultButtonLoop().clear();
        DriverStationSim.resetData();
        DriverStationSim.notifyNewData();
    }

    private void step() {
        DriverStationSim.notifyNewData();
        scheduler.run();
    }

    private void completeShortFill() {
        xbox.setXButton(true);
        step();
        assertEquals(1, fillOutput);
        xbox.setXButton(false);
        now += 1;
        step();
        assertEquals(CannonController.State.FILLED, controller.getState());
    }

    @Test void heldFillButtonDoesNotRepeatAndCompetingFillDoesNotExtendTimer() {
        xbox.setXButton(true);
        step();
        now = 0.5;
        xbox.setBButton(true);
        step();
        now = 1;
        step();
        assertEquals(0, fillOutput);
        assertEquals(CannonController.State.FILLED, controller.getState());
        now = 3;
        step();
        assertEquals(0, fillOutput);
    }

    @Test void heldRightTriggerCannotFireAgainAfterRefill() {
        completeShortFill();
        xbox.setLeftTriggerAxis(1);
        xbox.setRightTriggerAxis(1);
        step();
        assertEquals(0.2, fireOutput);
        counts = 180;
        now += 0.1;
        step();
        assertEquals(0, fireOutput);
        completeShortFill();
        assertEquals(0, fireOutput);
        xbox.setRightTriggerAxis(0);
        step();
        xbox.setRightTriggerAxis(1);
        step();
        assertEquals(0.2, fireOutput);
    }

    @Test void unarmedRightTriggerDoesNotFireAndArmingAloneDoesNotFire() {
        completeShortFill();
        xbox.setRightTriggerAxis(1);
        step();
        assertEquals(0, fireOutput);
        xbox.setLeftTriggerAxis(1);
        step();
        assertEquals(0, fireOutput);
        xbox.setRightTriggerAxis(0);
        step();
        xbox.setRightTriggerAxis(1);
        step();
        assertEquals(0.2, fireOutput);
    }

    @Test void backStopsAnUninterruptibleFireCycle() {
        completeShortFill();
        xbox.setLeftTriggerAxis(1);
        xbox.setRightTriggerAxis(1);
        step();
        assertEquals(0.2, fireOutput);
        xbox.setBackButton(true);
        step();
        assertEquals(0, fireOutput);
        assertEquals(0, fillOutput);
        assertEquals(CannonController.State.FAULT, controller.getState());
    }

    @Test void schedulerDisableStopsFillAndReenableDoesNotResume() {
        xbox.setXButton(true);
        step();
        assertEquals(1, fillOutput);
        DriverStationSim.setEnabled(false);
        step();
        assertEquals(0, fillOutput);
        DriverStationSim.setEnabled(true);
        now = 2;
        step();
        assertEquals(0, fillOutput);
        assertEquals(CannonController.State.EMPTY, controller.getState());
    }

    @Test void actualElevationBindingsHandleOverlapAndOperatorDisconnect() {
        xbox.setYButton(true);
        step();
        assertEquals(1, elevationOutput);
        xbox.setAButton(true);
        step();
        assertEquals(0, elevationOutput);
        xbox.setYButton(false);
        step();
        assertEquals(-1, elevationOutput);
        xbox.setAxisCount(0);
        xbox.setButtonCount(0);
        xbox.setPOVCount(0);
        step();
        assertEquals(0, elevationOutput);
    }

    private void heldFillMustBeReleasedAfterReconnect(boolean longFill) {
        if (longFill) xbox.setBButton(true); else xbox.setXButton(true);
        step();
        assertEquals(1, fillOutput);
        xbox.setAxisCount(0);
        xbox.setButtonCount(0);
        xbox.setPOVCount(0);
        step();
        assertEquals(0, fillOutput);
        now = 0.5;
        xbox.setAxisCount(6);
        xbox.setButtonCount(10);
        xbox.setPOVCount(1);
        if (longFill) xbox.setBButton(true); else xbox.setXButton(true);
        step();
        assertEquals(0, fillOutput);
        if (longFill) xbox.setBButton(false); else xbox.setXButton(false);
        step();
        if (longFill) xbox.setBButton(true); else xbox.setXButton(true);
        step();
        assertEquals(1, fillOutput);
    }

    @Test void heldShortFillDoesNotRestartAfterReconnect() {
        heldFillMustBeReleasedAfterReconnect(false);
    }

    @Test void heldLongFillDoesNotRestartAfterReconnect() {
        heldFillMustBeReleasedAfterReconnect(true);
    }

    @Test void heldElevationDoesNotResumeAfterReconnectUntilReleased() {
        xbox.setYButton(true);
        step();
        assertEquals(1, elevationOutput);
        xbox.setAxisCount(0);
        xbox.setButtonCount(0);
        xbox.setPOVCount(0);
        step();
        assertEquals(0, elevationOutput);
        xbox.setAxisCount(6);
        xbox.setButtonCount(10);
        xbox.setPOVCount(1);
        xbox.setYButton(true);
        step();
        assertEquals(0, elevationOutput);
        xbox.setYButton(false);
        step();
        xbox.setYButton(true);
        step();
        assertEquals(1, elevationOutput);
    }
}
