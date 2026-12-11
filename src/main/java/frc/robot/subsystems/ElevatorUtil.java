package frc.robot.subsystems;

import java.util.Objects;
import java.util.function.DoubleConsumer;
import com.ctre.phoenix.motorcontrol.can.TalonSRX;
import com.ctre.phoenix.motorcontrol.TalonSRXControlMode;
import edu.wpi.first.util.sendable.SendableBuilder;
import edu.wpi.first.wpilibj.DriverStation;
import edu.wpi.first.wpilibj.smartdashboard.SmartDashboard;
import edu.wpi.first.wpilibj2.command.SubsystemBase;
import frc.robot.Constants;

public class ElevatorUtil extends SubsystemBase {
    private final DoubleConsumer motorOutput;
    private double commandedOutput;

    public ElevatorUtil() {
        this(createHardwareOutput());
    }

    /** Output boundary also permits desktop simulation without a physical motor controller. */
    public ElevatorUtil(DoubleConsumer motorOutput) {
        this.motorOutput = Objects.requireNonNull(motorOutput);
        elevatorStop();
        SmartDashboard.putData("Cannon Elevation", this);
    }

    private static DoubleConsumer createHardwareOutput() {
        var motor = new TalonSRX(Constants.ELEVATOR);
        return value -> motor.set(TalonSRXControlMode.PercentOutput, value);
    }

    public void move(boolean up, boolean down) {
        setOutput(up == down ? 0 : up ? Constants.SPEED_UP : Constants.SPEED_DOWN);
    }

    public void elevatorStop() {
        setOutput(0);
    }

    private void setOutput(double value) {
        commandedOutput = value;
        motorOutput.accept(value);
    }

    @Override
    public void periodic() {
        if (!DriverStation.isTeleopEnabled()
                || !DriverStation.isJoystickConnected(Constants.OPERATOR_CONTROLLER_PORT)) {
            elevatorStop();
        }
    }

    @Override
    public void initSendable(SendableBuilder builder) {
        builder.setSmartDashboardType("Subsystem");
        builder.addDoubleProperty("Commanded Output", () -> commandedOutput, null);
        builder.addStringProperty("Direction",
                () -> commandedOutput > 0 ? "Up" : commandedOutput < 0 ? "Down" : "Stopped", null);
    }
}
