package frc.robot.control;

/** Nominal FUSCH 0-200 PSI transfer function. Verify endpoints against the installed gauge. */
public final class PressureSensor {
    private PressureSensor() {}
    public static double toPsi(double volts) { return toPsi(volts, 0.5, 4.5, 200); }
    public static double toPsi(double volts, double zeroVolts, double fullVolts, double fullPsi) {
        if (!Double.isFinite(volts) || !Double.isFinite(zeroVolts)
                || !Double.isFinite(fullVolts) || !Double.isFinite(fullPsi)
                || zeroVolts <= 0 || fullVolts <= zeroVolts || fullPsi <= 0
                || volts < zeroVolts - 0.05 || volts > fullVolts + 0.05) return Double.NaN;
        return Math.max(0, (volts - zeroVolts) * fullPsi / (fullVolts - zeroVolts));
    }
}
