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
import org.junit.jupiter.api.*;

class PressureOperatorTest {
    private final CommandScheduler scheduler = CommandScheduler.getInstance();
    private XboxControllerSim xbox;
    private CannonController controller;
    private double now, counts, psi, fill, fire;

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
        controller = new CannonController(true, 360, 1, 0.2, 2, 0.25,
                new CannonController.PressureSettings(true, 80, 100, 5, 110, 3, 0.2, 3, 1, 0.1));
        var cannon = new CannonUtil(controller, () -> now, () -> counts, () -> psi,
                () -> DriverStation.isTeleopEnabled() && DriverStation.isJoystickConnected(1),
                value -> fill = value, value -> fire = value);
        OperatorControls.configure(operator, new ElevatorUtil(value -> {}), cannon);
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
    private void step() { DriverStationSim.notifyNewData(); scheduler.run(); }
    private void ready() {
        xbox.setXButton(true);
        step();
        assertEquals(1, fill);
        xbox.setXButton(false);
        now += 0.1;
        psi = 80;
        step();
        assertEquals(0, fill);
        now += 0.21;
        step();
        assertEquals(CannonController.State.FILLED, controller.getState());
    }
    private void auto() {
        xbox.setPOV(90);
        step();
        xbox.setPOV(-1);
        step();
        assertEquals(CannonController.Mode.AUTO, controller.getMode());
    }
    private void fireAndDischarge() {
        xbox.setLeftTriggerAxis(1);
        xbox.setRightTriggerAxis(1);
        step();
        assertEquals(0.2, fire);
        counts += 180;
        psi = 0;
        now += 0.1;
        step();
        assertEquals(0, fire);
        assertEquals(0, fill);
        now += 0.11;
        step();
    }

    @Test void dpadSelectsExplicitModesWithoutStartingFill() {
        auto();
        assertEquals(0, fill);
        xbox.setPOV(270);
        step();
        assertEquals(CannonController.Mode.MANUAL, controller.getMode());
        assertEquals(0, fill);
    }

    @Test void autoRefillRunsWithinTheCancelableFireCommand() {
        auto();
        ready();
        fireAndDischarge();
        assertEquals(1, fill);
        scheduler.cancelAll();
        assertEquals(0, fill);
        assertEquals(CannonController.Mode.MANUAL, controller.getMode());
    }

    @Test void manualWaitsForFillAfterShot() {
        ready();
        fireAndDischarge();
        assertEquals(0, fill);
        assertEquals(CannonController.State.EMPTY, controller.getState());
        xbox.setXButton(true);
        step();
        assertEquals(1, fill);
    }

    @Test void readyMakesTwoPulsesOnBothOperatorRumbleMotors() {
        ready();
        assertTrue(DriverStationSim.getJoystickRumble(1, 0) > 0);
        assertTrue(DriverStationSim.getJoystickRumble(1, 1) > 0);
        now += 0.22;
        step();
        assertEquals(0, DriverStationSim.getJoystickRumble(1, 0));
        now += 0.13;
        step();
        assertTrue(DriverStationSim.getJoystickRumble(1, 0) > 0);
        now += 0.2;
        step();
        assertEquals(0, DriverStationSim.getJoystickRumble(1, 0));
    }

    @Test void sensorFaultCancelsReadyFeedbackAndBlocksFire() {
        ready();
        psi = Double.NaN;
        step();
        assertEquals(CannonController.State.FAULT, controller.getState());
        assertEquals(0, DriverStationSim.getJoystickRumble(1, 0));
        xbox.setLeftTriggerAxis(1);
        xbox.setRightTriggerAxis(1);
        step();
        assertEquals(0, fire);
        assertEquals(0, fill);
    }

    @Test void busyModeSelectionIsRejectedAndBackReturnsToManual() {
        auto();
        xbox.setXButton(true);
        step();
        xbox.setPOV(270);
        step();
        assertEquals(CannonController.Mode.AUTO, controller.getMode());
        xbox.setBackButton(true);
        step();
        assertEquals(0, fill);
        assertEquals(CannonController.Mode.MANUAL, controller.getMode());
    }

    @Test void heldDpadAfterReconnectDoesNotSelectAutoUntilReleased() {
        xbox.setAxisCount(0);
        xbox.setButtonCount(0);
        xbox.setPOVCount(0);
        step();
        xbox.setAxisCount(6);
        xbox.setButtonCount(10);
        xbox.setPOVCount(1);
        xbox.setPOV(90);
        step();
        assertEquals(CannonController.Mode.MANUAL, controller.getMode());
        xbox.setPOV(-1);
        step();
        auto();
    }
}
