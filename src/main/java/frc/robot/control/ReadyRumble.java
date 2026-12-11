package frc.robot.control;

/** Two 180ms pulses separated by 120ms; no blocking waits. */
public final class ReadyRumble {
    private double started = Double.NaN;
    public void start(double now) { started = now; }
    public void cancel() { started = Double.NaN; }
    public double output(double now) {
        double elapsed = now - started;
        if (!Double.isFinite(elapsed) || elapsed < 0 || elapsed >= 0.48) return 0;
        return elapsed < 0.18 || elapsed >= 0.30 ? 0.6 : 0;
    }
}
