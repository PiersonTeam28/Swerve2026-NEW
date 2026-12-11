package frc.robot;

import java.util.function.BooleanSupplier;
import edu.wpi.first.wpilibj.DriverStation;
import edu.wpi.first.wpilibj.GenericHID.RumbleType;
import frc.robot.control.CannonController.FillPreset;
import frc.robot.control.CannonController.Mode;
import edu.wpi.first.wpilibj2.command.CommandScheduler;
import edu.wpi.first.wpilibj2.command.Commands;
import edu.wpi.first.wpilibj2.command.button.CommandXboxController;
import frc.robot.commands.OperateElevator;
import frc.robot.subsystems.CannonUtil;
import frc.robot.subsystems.ElevatorUtil;

/** Cannon Operator bindings, independent of the swerve hardware. */
public final class OperatorControls {
    private OperatorControls() {}

    public static void configure(CommandXboxController operator, ElevatorUtil elevator, CannonUtil cannon) {
        cannon.setReadyRumbleOutput(value -> operator.getHID().setRumble(RumbleType.kBothRumble, value));
        BooleanSupplier active = () -> DriverStation.isTeleopEnabled()
                && DriverStation.isJoystickConnected(Constants.OPERATOR_CONTROLLER_PORT);
        boolean[] releasedSinceEnable = {false};
        // Poll before the bindings: reconnecting with controls held must not create a new request.
        CommandScheduler.getInstance().getDefaultButtonLoop().bind(() -> {
            if (!active.getAsBoolean()) {
                releasedSinceEnable[0] = false;
            } else if (!operator.getHID().getXButton() && !operator.getHID().getBButton()
                    && !operator.getHID().getYButton() && !operator.getHID().getAButton()
                    && operator.getHID().getLeftTriggerAxis() <= 0.5
                    && operator.getHID().getRightTriggerAxis() <= 0.5
                    && operator.getHID().getPOV() == -1) {
                releasedSinceEnable[0] = true;
            }
        });
        BooleanSupplier controlsEnabled = () -> active.getAsBoolean() && releasedSinceEnable[0];
        elevator.setDefaultCommand(new OperateElevator(elevator,
                () -> operator.getHID().getYButton(), () -> operator.getHID().getAButton(),
                controlsEnabled));
        operator.x().and(controlsEnabled).onTrue(cannon.fillCommand(FillPreset.SHORT));
        operator.b().and(controlsEnabled).onTrue(cannon.fillCommand(FillPreset.LONG));
        operator.povLeft().and(controlsEnabled).onTrue(cannon.modeCommand(Mode.MANUAL));
        operator.povRight().and(controlsEnabled).onTrue(cannon.modeCommand(Mode.AUTO));
        // Arm first, then press fire. Release does not cancel an accepted half turn.
        operator.rightTrigger().and(controlsEnabled)
                .onTrue(cannon.fireCommand(operator.leftTrigger()::getAsBoolean));
        // No subsystem requirement: Stop must remain available while a cycle rejects new requests.
        operator.back().onTrue(Commands.runOnce(cannon::stop));
    }
}
