package frc.robot.subsystems;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import com.ctre.phoenix.motorcontrol.can.TalonSRX;
import com.ctre.phoenix.motorcontrol.TalonSRXControlMode;
import edu.wpi.first.util.sendable.SendableBuilder;
import edu.wpi.first.wpilibj.AnalogInput;
import edu.wpi.first.wpilibj.DriverStation;
import edu.wpi.first.wpilibj.Encoder;
import edu.wpi.first.wpilibj.Timer;
import edu.wpi.first.wpilibj.smartdashboard.SmartDashboard;
import edu.wpi.first.wpilibj2.command.Command;
import edu.wpi.first.wpilibj2.command.Commands;
import edu.wpi.first.wpilibj2.command.FunctionalCommand;
import edu.wpi.first.wpilibj2.command.SubsystemBase;
import frc.robot.Constants;
import frc.robot.control.CannonController;
import frc.robot.control.CannonController.FillPreset;
import frc.robot.control.CannonController.Mode;
import frc.robot.control.PressureSensor;
import frc.robot.control.ReadyRumble;

/** I/O adapter for pressure-based filling, bounded firing and Operator feedback. */
public class CannonUtil extends SubsystemBase {
    private final CannonController controller;
    private final DoubleSupplier clock;
    private final DoubleSupplier encoderCounts;
    private final DoubleSupplier pressurePsi;
    private DoubleSupplier pressureVolts = () -> Double.NaN;
    private final BooleanSupplier operatorActive;
    private final DoubleConsumer fillOutput;
    private final DoubleConsumer fireOutput;
    private final frc.robot.control.DryEncoderJog dryEncoderJog = new frc.robot.control.DryEncoderJog();
    private final ReadyRumble readyRumble = new ReadyRumble();
    private DoubleConsumer rumbleOutput = value -> {};
    private int lastReadySequence;

    private static final class Hardware {
        final TalonSRX fillValve = new TalonSRX(Constants.FILL_VALVE);
        final TalonSRX firingMotor = new TalonSRX(Constants.FIRING_MOTOR);
        final Encoder encoder = new Encoder(Constants.TRIGGER_ENCODER_A, Constants.TRIGGER_ENCODER_B);
        final AnalogInput pressure = new AnalogInput(Constants.PRESSURE_ANALOG_CHANNEL);
    }

    public CannonUtil() { this(new Hardware()); }

    private CannonUtil(Hardware hardware) {
        this(new CannonController(Constants.CANNON_HARDWARE_VERIFIED,
                        Constants.TRIGGER_COUNTS_PER_REVOLUTION, Constants.TRIGGER_ENCODER_DIRECTION,
                        Constants.TRIGGER_OUTPUT, Constants.TRIGGER_TIMEOUT_SECONDS,
                        Constants.TRIGGER_STALL_SECONDS,
                        new CannonController.PressureSettings(Constants.PRESSURE_SENSOR_VERIFIED,
                                Constants.SHORT_TARGET_PSI, Constants.LONG_TARGET_PSI,
                                Constants.EMPTY_THRESHOLD_PSI, Constants.MAXIMUM_PRESSURE_PSI,
                                Constants.PRESSURE_TOLERANCE_PSI, Constants.PRESSURE_SETTLE_SECONDS,
                                Constants.FILL_TIMEOUT_SECONDS, Constants.DISCHARGE_TIMEOUT_SECONDS,
                                Constants.EMPTY_CONFIRM_SECONDS), Constants.TRIGGER_STOP_TOLERANCE_COUNTS),
                Timer::getFPGATimestamp, hardware.encoder::get,
                () -> PressureSensor.toPsi(hardware.pressure.getVoltage(),
                        Constants.PRESSURE_ZERO_VOLTS, Constants.PRESSURE_FULL_VOLTS,
                        Constants.PRESSURE_FULL_SCALE_PSI),
                () -> DriverStation.isTeleopEnabled()
                        && DriverStation.isJoystickConnected(Constants.OPERATOR_CONTROLLER_PORT),
                value -> hardware.fillValve.set(TalonSRXControlMode.PercentOutput, value),
                value -> hardware.firingMotor.set(TalonSRXControlMode.PercentOutput, value));
        pressureVolts = hardware.pressure::getVoltage;
    }

    /** Legacy timed simulation boundary. Production always provides pressure settings and I/O. */
    public CannonUtil(CannonController controller, DoubleSupplier clock, DoubleSupplier encoderCounts,
            BooleanSupplier operatorActive, DoubleConsumer fillOutput, DoubleConsumer fireOutput) {
        this(controller, clock, encoderCounts, () -> Double.NaN, operatorActive, fillOutput, fireOutput);
    }

    public CannonUtil(CannonController controller, DoubleSupplier clock, DoubleSupplier encoderCounts,
            DoubleSupplier pressurePsi, BooleanSupplier operatorActive,
            DoubleConsumer fillOutput, DoubleConsumer fireOutput) {
        this.controller = controller;
        this.clock = clock;
        this.encoderCounts = encoderCounts;
        this.pressurePsi = pressurePsi;
        this.operatorActive = operatorActive;
        this.fillOutput = fillOutput;
        this.fireOutput = fireOutput;
        writeOutputs();
        SmartDashboard.putData("Cannon", this);
    }

    public void setReadyRumbleOutput(DoubleConsumer output) {
        rumbleOutput.accept(0);
        rumbleOutput = output;
        rumbleOutput.accept(0);
    }

    public Command fillCommand(FillPreset preset) {
        return cycleCommand(() -> controller.isPressureControlled()
                ? controller.requestPressureFill(clock.getAsDouble(), preset, pressurePsi.getAsDouble())
                : controller.requestFill(clock.getAsDouble(),
                        preset == FillPreset.SHORT ? Constants.SHORT_FILL_SECONDS : Constants.LONG_FILL_SECONDS));
    }

    /** No timed fallback is allowed by a controller with pressure settings. */
    public Command fillCommand(double durationSeconds) {
        return cycleCommand(() -> controller.requestFill(clock.getAsDouble(), durationSeconds));
    }

    public Command modeCommand(Mode mode) {
        // Do not acquire the subsystem: busy switches are rejected without canceling an operation.
        return Commands.runOnce(() -> {
            if (operatorActive.getAsBoolean()) controller.selectMode(mode);
            writeOutputs();
        });
    }

    public Command fireCommand(BooleanSupplier armed) {
        return cycleCommand(() -> armed.getAsBoolean()
                && controller.requestFire(clock.getAsDouble(), encoderCounts.getAsDouble(),
                        pressurePsi.getAsDouble()));
    }

    private Command cycleCommand(BooleanSupplier request) {
        boolean[] accepted = {false};
        return new FunctionalCommand(
                () -> {
                    accepted[0] = false;
                    if (operatorActive.getAsBoolean()) accepted[0] = request.getAsBoolean();
                    else controller.abort();
                    writeOutputs();
                },
                () -> {},
                interrupted -> { if (interrupted && accepted[0]) stop(); },
                () -> !accepted[0] || !controller.isCycleActive(),
                this
        ).withInterruptBehavior(Command.InterruptionBehavior.kCancelIncoming);
    }

    @Override
    public void periodic() {
        double now = clock.getAsDouble();
        controller.update(now, encoderCounts.getAsDouble(), pressurePsi.getAsDouble(),
                operatorActive.getAsBoolean());
        if (controller.getReadySequence() != lastReadySequence) {
            lastReadySequence = controller.getReadySequence();
            readyRumble.start(now);
        }
        writeOutputs();
    }

    public void stop() {
        dryEncoderJog.update(clock.getAsDouble(), encoderCounts.getAsDouble(), false, false, false, false);
        controller.abort();
        readyRumble.cancel();
        writeOutputs();
    }


    /** Called only by the opt-in Test-mode path; never runs the normal firing sequence. */
    public void runDryEncoderTest(boolean active, boolean arm, boolean jog, boolean stopRequested) {
        controller.abort();
        readyRumble.cancel();
        rumbleOutput.accept(0);
        fillOutput.accept(0);
        double count = encoderCounts.getAsDouble();
        dryEncoderJog.update(clock.getAsDouble(), count, active, arm, jog, stopRequested);
        fireOutput.accept(dryEncoderJog.getOutput());
        SmartDashboard.putNumber("Cannon Dry Test/Encoder Counts", count);
        SmartDashboard.putNumber("Cannon Dry Test/Motor Output", dryEncoderJog.getOutput());
        SmartDashboard.putString("Cannon Dry Test/Status", dryEncoderJog.getStatus());
    }

    private void writeOutputs() {
        // Close one path before energizing the other.
        if (controller.getFireOutput() > 0) {
            fillOutput.accept(0);
            fireOutput.accept(controller.getFireOutput());
        } else {
            fireOutput.accept(0);
            fillOutput.accept(controller.getFillOutput());
        }
        if (!operatorActive.getAsBoolean() || controller.getState() != CannonController.State.FILLED) {
            readyRumble.cancel();
        }
        rumbleOutput.accept(readyRumble.output(clock.getAsDouble()));
    }

    @Override
    public void initSendable(SendableBuilder builder) {
        builder.setSmartDashboardType("Subsystem");
        builder.addStringProperty("Mode", () -> controller.getMode().name(), null);
        builder.addStringProperty("State", () -> controller.getState().name(), null);
        builder.addStringProperty("Status", controller::getStatus, null);
        builder.addDoubleProperty("Pressure PSI", pressurePsi, null);
        builder.addDoubleProperty("Pressure Sensor Volts", () -> pressureVolts.getAsDouble(), null);
        builder.addDoubleProperty("Target PSI", controller::getTargetPsi, null);
        builder.addDoubleProperty("Fill Commanded Output", controller::getFillOutput, null);
        builder.addDoubleProperty("Fire Commanded Output", controller::getFireOutput, null);
        builder.addDoubleProperty("Trigger Encoder Counts", encoderCounts, null);
        builder.addBooleanProperty("Operator Active", operatorActive, null);
        builder.addBooleanProperty("Hardware Verified", () -> Constants.CANNON_HARDWARE_VERIFIED, null);
        builder.addBooleanProperty("Pressure Sensor Verified", () -> Constants.PRESSURE_SENSOR_VERIFIED, null);
    }
}
