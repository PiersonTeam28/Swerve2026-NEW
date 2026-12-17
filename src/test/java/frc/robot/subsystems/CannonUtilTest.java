package frc.robot.subsystems;

import static org.junit.jupiter.api.Assertions.*;
import edu.wpi.first.hal.HAL;
import edu.wpi.first.wpilibj2.command.CommandScheduler;
import frc.robot.control.CannonController;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CannonUtilTest {
    @BeforeAll static void initializeHal() { assertTrue(HAL.initialize(500, 0)); }
    @AfterEach void cleanup() { CommandScheduler.getInstance().unregisterAllSubsystems(); }

    static class Rig {
        double now;
        double count;
        boolean active = true;
        double fill;
        double fire;
        final CannonController controller = new CannonController(true, 360, 1, 0.2, 2, 0.25);
        final CannonUtil cannon = new CannonUtil(controller, () -> now, () -> count, () -> active,
                value -> fill = value, value -> fire = value);
        void completeFill() {
            cannon.fillCommand(1).initialize();
            now = 1;
            cannon.periodic();
        }
    }

    @Test void fillCommandAppliesValveAndStopsAtDeadline() {
        var r = new Rig();
        r.cannon.fillCommand(1).initialize();
        assertEquals(1, r.fill);
        assertEquals(0, r.fire);
        r.now = 1;
        r.cannon.periodic();
        assertEquals(0, r.fill);
    }

    @Test void fireChecksArmAtExecutionRatherThanWhenBindingsAreCreated() {
        var r = new Rig();
        boolean[] arm = {false};
        var command = r.cannon.fireCommand(() -> arm[0]);
        r.completeFill();
        command.initialize();
        assertEquals(0, r.fire);
        arm[0] = true;
        command.initialize();
        assertEquals(0.2, r.fire);
        r.count = 360;
        r.now = 1.1;
        r.cannon.periodic();
        assertEquals(0, r.fire);
        assertEquals(0, r.fill);
    }

    @Test void inactiveOperatorCannotStartFillOrFire() {
        var r = new Rig();
        r.active = false;
        r.cannon.fillCommand(1).initialize();
        assertEquals(0, r.fill);
        r.active = true;
        r.completeFill();
        r.active = false;
        r.cannon.fireCommand(() -> true).initialize();
        assertEquals(0, r.fire);
        assertEquals(CannonController.State.EMPTY, r.controller.getState());
    }

    @Test void periodicDisconnectStopsBothOutputsAndDoesNotResume() {
        var r = new Rig();
        r.completeFill();
        r.cannon.fireCommand(() -> true).initialize();
        assertEquals(0.2, r.fire);
        r.active = false;
        r.cannon.periodic();
        assertEquals(0, r.fire);
        assertEquals(0, r.fill);
        r.active = true;
        r.cannon.periodic();
        assertEquals(0, r.fire);
        assertEquals(CannonController.State.FAULT, r.controller.getState());
    }

    @Test void stopAppliesZeroImmediatelyAndDoesNotClearFiringFault() {
        var r = new Rig();
        r.completeFill();
        r.cannon.fireCommand(() -> true).initialize();
        r.cannon.stop();
        assertEquals(0, r.fire);
        assertEquals(0, r.fill);
        r.cannon.fillCommand(1).initialize();
        assertEquals(0, r.fill);
        assertEquals(CannonController.State.FAULT, r.controller.getState());
    }

    @Test void schedulerCancellationStopsAnActiveFireCycle() {
        edu.wpi.first.wpilibj.simulation.DriverStationSim.resetData();
        edu.wpi.first.wpilibj.simulation.DriverStationSim.setDsAttached(true);
        edu.wpi.first.wpilibj.simulation.DriverStationSim.setEnabled(true);
        edu.wpi.first.wpilibj.simulation.DriverStationSim.notifyNewData();
        var scheduler = CommandScheduler.getInstance();
        var r = new Rig();
        r.completeFill();
        var command = r.cannon.fireCommand(() -> true);
        scheduler.schedule(command);
        scheduler.run();
        assertEquals(0.2, r.fire);
        scheduler.cancelAll();
        assertEquals(0, r.fire);
        assertEquals(CannonController.State.FAULT, r.controller.getState());
        edu.wpi.first.wpilibj.simulation.DriverStationSim.resetData();
        edu.wpi.first.wpilibj.simulation.DriverStationSim.notifyNewData();
    }
}
