// Copyright (c) FIRST and other WPILib contributors.
// Open Source Software; you can modify and/or share it under the terms of
// the WPILib BSD license file in the root directory of this project.

package frc.robot;

/** Add your docs here. */
public class Constants {
    public static final boolean ENABLE_DRY_ENCODER_TEST = false; // Opt-in, gas-isolated Test mode only.
    /*
     * CAN ID Mappings
     */
    public static final int ELEVATOR = 15;
    public static final int FIRING_MOTOR = 20; // Physically traced at the robot: cam/trigger motor.
    public static final int FILL_VALVE = 16; // Physically traced at the robot: gas fill actuator.

    // Swerve Drive CAN IDs
    public static final int FRONT_LEFT_ANGLEMOTOR = 9;
    public static final int FRONT_LEFT_DRIVEMOTOR = 3;
    public static final int FRONT_LEFT_ABSOLUTE_ENCODER = 10;
    public static final int FRONT_LEFT_ABSOLUTE_ANGLE_OFFSET = 9999;

    public static final int FRONT_RIGHT_ANGLEMOTOR = 4;
    public static final int FRONT_RIGHT_DRIVEMOTOR = 5;
    public static final int FRONT_RIGHT_ABSOLUTE_ENCODER = 11;
    public static final int FRONT_RIGHT_ABSOLUTE_ANGLE_OFFSET = 9999;
    
    public static final int BACK_LEFT_ANGLEMOTOR = 8;
    public static final int BACK_LEFT_DRIVEMOTOR = 2;
    public static final int BACK_LEFT_ABSOLUTE_ENCODER = 12;
    public static final int BACK_LEFT_ABSOLUTE_ANGLE_OFFSET = 9999;

    public static final int BACK_RIGHT_ANGLEMOTOR = 35;
    public static final int BACK_RIGHT_DRIVEMOTOR = 30;
    public static final int BACK_RIGHT_ABSOLUTE_ENCODER = 13;
    public static final int BACK_RIGHT_ABSOLUTE_ANGLE_OFFSET = 9999;

    public static final int PIGEON_2 = 14;

    public static final int PDP = 28;

    /*
     * Elevator Constants
     */
    public static final double SPEED_UP = 1.0;
    public static final double SPEED_DOWN = -1.0;
    public static final double ELEVATOR_STOP = 0.0;

    public static final int OPERATOR_CONTROLLER_PORT = 1;
    public static final double SHORT_FILL_SECONDS = 1.0;
    public static final double LONG_FILL_SECONDS = 1.5;

    // Commissioning gates: leave inhibited until wiring/valve behavior is verified.
    public static final boolean CANNON_HARDWARE_VERIFIED = true;
    public static final int TRIGGER_ENCODER_A = 0;
    public static final int TRIGGER_ENCODER_B = 1;
    // WPILib Encoder.get() counts for ONE revolution of the actual trigger mechanism,
    // PG71 exact reduction times 7 motor-shaft pulses; confirm HOME alignment in dry tests.
    public static final double TRIGGER_COUNTS_PER_REVOLUTION = 7.0 * 226233.0 / 3179.0;
    public static final int TRIGGER_ENCODER_DIRECTION = 1; // +1 or -1; verify with firing direction.
    public static final double TRIGGER_OUTPUT = 1.0; // Cam motion verified at 10%; full-cycle stopping still requires validation.
    public static final double TRIGGER_TIMEOUT_SECONDS = 2.0;
    public static final double TRIGGER_STALL_SECONDS = 0.25;
    public static final double TRIGGER_STOP_TOLERANCE_COUNTS = 1.0; // Validate on depressurized mechanism.

    // FUSCH 0-200 PSI sensor, nominal 0.5-4.5 V output. Verify port, pinout and gauge calibration.
    public static final int PRESSURE_ANALOG_CHANNEL = 0;
    public static final boolean PRESSURE_SENSOR_VERIFIED = true;
    public static final double PRESSURE_ZERO_VOLTS = 0.49;
    public static final double PRESSURE_FULL_VOLTS = 4.5;
    public static final double PRESSURE_FULL_SCALE_PSI = 200;
    // Deliberately unconfigured: no operating pressure is assumed safe by this code.
    public static final double SHORT_TARGET_PSI = 25;
    public static final double LONG_TARGET_PSI = 40;
    public static final double EMPTY_THRESHOLD_PSI = 0;
    public static final double MAXIMUM_PRESSURE_PSI = 60;
    public static final double PRESSURE_TOLERANCE_PSI = 2;
    public static final double PRESSURE_SETTLE_SECONDS = 0.25;
    public static final double FILL_TIMEOUT_SECONDS = 10;
    public static final double DISCHARGE_TIMEOUT_SECONDS = 2;
    public static final double EMPTY_CONFIRM_SECONDS = 0.1;

}
