package frc.robot.subsystems;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import com.ctre.phoenix.motorcontrol.can.TalonSRX;
import com.ctre.phoenix.motorcontrol.TalonSRXControlMode;
import edu.wpi.first.util.sendable.SendableBuilder;
import edu.wpi.first.wpilibj.DriverStation;
import edu.wpi.first.wpilibj.Encoder;
import edu.wpi.first.wpilibj.Timer;
import edu.wpi.first.wpilibj.smartdashboard.SmartDashboard;
import edu.wpi.first.wpilibj2.command.Command;
import edu.wpi.first.wpilibj2.command.FunctionalCommand;
import edu.wpi.first.wpilibj2.command.SubsystemBase;
import frc.robot.Constants;
import frc.robot.control.CannonController;

/** Hardware adapter for the timed-fill / single-cycle cannon controller. */
public class CannonUtil extends SubsystemBase {
    private final CannonController controller;
    private final DoubleSupplier clock;
    private final DoubleSupplier encoderCounts;
    private final BooleanSupplier operatorActive;
    private final DoubleConsumer fillOutput;
    private final DoubleConsumer fireOutput;

    private static final class Hardware {
        final TalonSRX fillValve = new TalonSRX(Constants.FILL_VALVE);
        final TalonSRX firingMotor = new TalonSRX(Constants.FIRING_MOTOR);
        final Encoder encoder = new Encoder(Constants.TRIGGER_ENCODER_A, Constants.TRIGGER_ENCODER_B);
    }

    public CannonUtil() {
        this(new Hardware());
    }

    private CannonUtil(Hardware hardware) {
        this(new CannonController(Constants.CANNON_HARDWARE_VERIFIED,
                        Constants.TRIGGER_COUNTS_PER_REVOLUTION, Constants.TRIGGER_ENCODER_DIRECTION,
                        Constants.TRIGGER_OUTPUT, Constants.TRIGGER_TIMEOUT_SECONDS,
                        Constants.TRIGGER_STALL_SECONDS),
                Timer::getFPGATimestamp, hardware.encoder::get,
                () -> DriverStation.isTeleopEnabled()
                        && DriverStation.isJoystickConnected(Constants.OPERATOR_CONTROLLER_PORT),
                value -> hardware.fillValve.set(TalonSRXControlMode.PercentOutput, value),
                value -> hardware.firingMotor.set(TalonSRXControlMode.PercentOutput, value));
    }

    /** Injectable I/O for desktop simulation and integration tests. */
    public CannonUtil(CannonController controller, DoubleSupplier clock, DoubleSupplier encoderCounts,
            BooleanSupplier operatorActive, DoubleConsumer fillOutput, DoubleConsumer fireOutput) {
        this.controller = controller;
        this.clock = clock;
        this.encoderCounts = encoderCounts;
        this.operatorActive = operatorActive;
        this.fillOutput = fillOutput;
        this.fireOutput = fireOutput;
        writeOutputs();
        SmartDashboard.putData("Cannon", this);
    }

    public Command fillCommand(double durationSeconds) {
        return cycleCommand(CannonController.State.FILLING,
                () -> controller.requestFill(clock.getAsDouble(), durationSeconds));
    }

    /** The arm input is evaluated at the fire-button edge, not while creating bindings. */
    public Command fireCommand(BooleanSupplier armed) {
        return cycleCommand(CannonController.State.FIRING,
                () -> armed.getAsBoolean()
                        && controller.requestFire(clock.getAsDouble(), encoderCounts.getAsDouble()));
    }

    private Command cycleCommand(CannonController.State runningState, BooleanSupplier request) {
        boolean[] accepted = {false};
        return new FunctionalCommand(
                () -> {
                    accepted[0] = false;
                    if (operatorActive.getAsBoolean()) {
                        accepted[0] = request.getAsBoolean();
                    } else {
                        controller.abort();
                    }
                    writeOutputs();
                },
                () -> {},
                interrupted -> {
                    if (interrupted && accepted[0]) stop();
                },
                () -> !accepted[0] || controller.getState() != runningState,
                this
        ).withInterruptBehavior(Command.InterruptionBehavior.kCancelIncoming);
    }


    @Override
    public void periodic() {
        controller.update(clock.getAsDouble(), encoderCounts.getAsDouble(), operatorActive.getAsBoolean());
        writeOutputs();
    }

    public void stop() {
        controller.abort();
        writeOutputs();
    }

    private void writeOutputs() {
        // Close the fill path before applying any firing output.
        fillOutput.accept(controller.getFillOutput());
        fireOutput.accept(controller.getFireOutput());
    }

    @Override
    public void initSendable(SendableBuilder builder) {
        builder.setSmartDashboardType("Subsystem");
        builder.addStringProperty("State", () -> controller.getState().name(), null);
        builder.addStringProperty("Status", controller::getStatus, null);
        builder.addDoubleProperty("Fill Commanded Output", controller::getFillOutput, null);
        builder.addDoubleProperty("Fire Commanded Output", controller::getFireOutput, null);
        builder.addDoubleProperty("Trigger Encoder Counts", encoderCounts, null);
        builder.addBooleanProperty("Operator Active", operatorActive, null);
        builder.addBooleanProperty("Hardware Verified", () -> Constants.CANNON_HARDWARE_VERIFIED, null);
    }
}
