package frc.robot.control;

/**
 * Hardware-independent cannon sequence. A completed timed fill does not prove pressure.
 * All timestamps are monotonic seconds; encoder counts are WPILib decoded counts.
 */
public final class CannonController {
    public enum State { EMPTY, FILLING, FILLED, FIRING, FAULT }

    private final boolean hardwareVerified;
    private final double countsPerTriggerRevolution;
    private final int encoderDirection;
    private final double fireOutput;
    private final double fireTimeoutSeconds;
    private final double stallTimeoutSeconds;

    private State state = State.EMPTY;
    private String status;
    private double deadline;
    private double fireStartCount;
    private double lastProgress;
    private double lastProgressTime;

    public CannonController(boolean hardwareVerified, double countsPerTriggerRevolution,
            int encoderDirection, double fireOutput, double fireTimeoutSeconds,
            double stallTimeoutSeconds) {
        this.hardwareVerified = hardwareVerified;
        this.countsPerTriggerRevolution = countsPerTriggerRevolution;
        this.encoderDirection = encoderDirection;
        this.fireOutput = fireOutput;
        this.fireTimeoutSeconds = fireTimeoutSeconds;
        this.stallTimeoutSeconds = stallTimeoutSeconds;
        status = hardwareVerified ? "Empty - request a timed fill" : "Fill/fire blocked: hardware not verified";
    }

    public boolean requestFill(double now, double durationSeconds) {
        if (state != State.EMPTY) return false;
        if (!hardwareVerified) {
            status = "Fill/fire blocked: hardware not verified";
            return false;
        }
        if (!Double.isFinite(now) || !Double.isFinite(durationSeconds) || durationSeconds <= 0
                || !Double.isFinite(now + durationSeconds)) {
            status = "Fill blocked: invalid duration or timestamp";
            return false;
        }
        deadline = now + durationSeconds;
        state = State.FILLING;
        status = "Timed fill in progress - pressure unmeasured";
        return true;
    }

    public boolean requestFire(double now, double encoderCount) {
        if (state != State.FILLED || !hardwareVerified) return false;
        if (!calibrationValid()) {
            status = "Fire blocked: encoder/output/time-limit calibration required";
            return false;
        }
        if (!Double.isFinite(now) || !Double.isFinite(encoderCount)) {
            fault("Invalid firing timestamp or encoder reading");
            return false;
        }
        fireStartCount = encoderCount;
        lastProgress = 0;
        lastProgressTime = now;
        deadline = now + fireTimeoutSeconds;
        state = State.FIRING;
        status = "Firing one half turn";
        return true;
    }

    public void update(double now, double encoderCount, boolean active) {
        if (!active) {
            abort();
            return;
        }
        if (state != State.FILLING && state != State.FIRING) return;
        if (!Double.isFinite(now)) {
            fault("Invalid timestamp");
            return;
        }
        if (state == State.FILLING) {
            if (now >= deadline) {
                state = State.FILLED;
                status = "Timed fill complete - pressure unmeasured";
            }
            return;
        }
        if (!Double.isFinite(encoderCount)) {
            fault("Invalid encoder reading");
            return;
        }
        if (now >= deadline) {
            fault("Firing time limit exceeded");
            return;
        }
        double progress = (encoderCount - fireStartCount) * encoderDirection;
        if (progress < lastProgress - 1) {
            fault("Encoder moved in the wrong direction");
        } else if (progress >= countsPerTriggerRevolution / 2.0) {
            state = State.EMPTY;
            status = "Trigger cycle complete - refill required";
        } else {
            if (progress > lastProgress) {
                lastProgress = progress;
                lastProgressTime = now;
            }
            if (now - lastProgressTime >= stallTimeoutSeconds) {
                fault("No forward encoder progress");
            }
        }
    }

    /** Stop without resuming later. Incomplete firing requires physical inspection before restart. */
    public void abort() {
        if (state == State.FAULT) return;
        if (state == State.FIRING) {
            fault("Firing interrupted - inspect/re-index trigger before robot-code restart");
        } else {
            state = State.EMPTY;
            status = hardwareVerified ? "Stopped - refill required" : "Fill/fire blocked: hardware not verified";
        }
    }

    private boolean calibrationValid() {
        return Double.isFinite(countsPerTriggerRevolution) && countsPerTriggerRevolution >= 2
                && (encoderDirection == 1 || encoderDirection == -1)
                && Double.isFinite(fireOutput) && fireOutput > 0 && fireOutput <= 1
                && Double.isFinite(fireTimeoutSeconds) && fireTimeoutSeconds > 0
                && Double.isFinite(stallTimeoutSeconds) && stallTimeoutSeconds > 0
                && stallTimeoutSeconds <= fireTimeoutSeconds;
    }

    private void fault(String reason) {
        state = State.FAULT;
        status = reason;
    }

    public State getState() { return state; }
    public String getStatus() { return status; }
    public double getFillOutput() { return state == State.FILLING ? 1.0 : 0.0; }
    public double getFireOutput() { return state == State.FIRING ? fireOutput : 0.0; }
}
