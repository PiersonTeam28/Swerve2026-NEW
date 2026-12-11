package frc.robot.commands;

import java.util.function.BooleanSupplier;
import edu.wpi.first.wpilibj2.command.Command;
import frc.robot.subsystems.ElevatorUtil;

/** Continuously resolves current inputs, including overlapping direction buttons. */
public class OperateElevator extends Command {
    private final ElevatorUtil elevator;
    private final BooleanSupplier up;
    private final BooleanSupplier down;
    private final BooleanSupplier operatorActive;

    public OperateElevator(ElevatorUtil elevator, BooleanSupplier up, BooleanSupplier down,
            BooleanSupplier operatorActive) {
        this.elevator = elevator;
        this.up = up;
        this.down = down;
        this.operatorActive = operatorActive;
        addRequirements(elevator);
    }

    @Override
    public void execute() {
        if (operatorActive.getAsBoolean()) {
            elevator.move(up.getAsBoolean(), down.getAsBoolean());
        } else {
            elevator.elevatorStop();
        }
    }

    @Override
    public void end(boolean interrupted) {
        elevator.elevatorStop();
    }
}
