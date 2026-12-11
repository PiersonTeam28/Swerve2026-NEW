package frc.robot.control;

/** Hardware-independent cannon sequence; all timestamps are monotonic seconds. */
public final class CannonController {
    public enum State { EMPTY, FILLING, SETTLING, FILLED, FIRING, VERIFYING_DISCHARGE, FAULT }
    public enum Mode { MANUAL, AUTO }
    public enum FillPreset { SHORT, LONG }

    /** All pressures and timing limits must be established during physical commissioning. */
    public record PressureSettings(boolean verified, double shortPsi, double longPsi,
            double emptyPsi, double maximumPsi, double tolerancePsi, double settleSeconds,
            double fillTimeoutSeconds, double dischargeTimeoutSeconds, double emptyConfirmSeconds) {
        boolean valid() {
            double[] values = {shortPsi, longPsi, emptyPsi, maximumPsi, tolerancePsi,
                    settleSeconds, fillTimeoutSeconds, dischargeTimeoutSeconds, emptyConfirmSeconds};
            for (double value : values) if (!Double.isFinite(value)) return false;
            return verified && emptyPsi >= 0 && tolerancePsi > 0
                    && shortPsi > emptyPsi + tolerancePsi && longPsi >= shortPsi
                    && longPsi + tolerancePsi <= maximumPsi && maximumPsi <= 200
                    && settleSeconds > 0 && fillTimeoutSeconds > settleSeconds
                    && dischargeTimeoutSeconds > emptyConfirmSeconds && emptyConfirmSeconds > 0;
        }
        double target(FillPreset preset) { return preset == FillPreset.SHORT ? shortPsi : longPsi; }
    }

    private final boolean hardwareVerified;
    private final double countsPerTriggerRevolution;
    private final int encoderDirection;
    private final double fireOutput;
    private final double fireTimeoutSeconds;
    private final double stallTimeoutSeconds;
    private final PressureSettings pressureSettings;
    private final double stoppedToleranceCounts;
    private double expectedStopCount = Double.NaN;

    private State state = State.EMPTY;
    private Mode mode = Mode.MANUAL;
    private FillPreset preset = FillPreset.SHORT;
    private String status;
    private double deadline;
    private double fireStartCount;
    private double lastProgress;
    private double lastProgressTime;
    private double settleStarted;
    private double emptySince = Double.NaN;
    private double lastPressure = Double.NaN;
    private int readySequence;

    /** Legacy timed-fill API; production uses the pressure-settings constructor. */
    public CannonController(boolean hardwareVerified, double countsPerTriggerRevolution,
            int encoderDirection, double fireOutput, double fireTimeoutSeconds,
            double stallTimeoutSeconds) {
        this(hardwareVerified, countsPerTriggerRevolution, encoderDirection, fireOutput,
                fireTimeoutSeconds, stallTimeoutSeconds, null);
    }

    public CannonController(boolean hardwareVerified, double countsPerTriggerRevolution,
            int encoderDirection, double fireOutput, double fireTimeoutSeconds,
            double stallTimeoutSeconds, PressureSettings pressureSettings) {
        this(hardwareVerified, countsPerTriggerRevolution, encoderDirection, fireOutput,
                fireTimeoutSeconds, stallTimeoutSeconds, pressureSettings, 1.0);
    }

    public CannonController(boolean hardwareVerified, double countsPerTriggerRevolution,
            int encoderDirection, double fireOutput, double fireTimeoutSeconds,
            double stallTimeoutSeconds, PressureSettings pressureSettings, double stoppedToleranceCounts) {

        this.hardwareVerified = hardwareVerified;
        this.countsPerTriggerRevolution = countsPerTriggerRevolution;
        this.encoderDirection = encoderDirection;
        this.fireOutput = fireOutput;
        this.fireTimeoutSeconds = fireTimeoutSeconds;
        this.stallTimeoutSeconds = stallTimeoutSeconds;
        this.pressureSettings = pressureSettings;
        this.stoppedToleranceCounts = stoppedToleranceCounts;
        status = hardwareVerified ? "Manual - initial fill required" : "Fill/fire blocked: hardware not verified";
    }

    public boolean selectMode(Mode requested) {
        if (requested == null || isCycleActive() || state == State.FAULT) return false;
        if (requested == Mode.AUTO && (!hardwareVerified || pressureSettings == null
                || !pressureSettings.valid())) return false;
        mode = requested;
        status = requested == Mode.AUTO ? "Auto selected - initial fill still required"
                : "Manual selected";
        return true;
    }

    public boolean requestFill(double now, double durationSeconds) {
        if (pressureSettings != null || state != State.EMPTY) return false;
        if (!hardwareVerified) {
            status = "Fill/fire blocked: hardware not verified";
            return false;
        }
        if (!Double.isFinite(now) || !Double.isFinite(durationSeconds) || durationSeconds <= 0
                || !Double.isFinite(now + durationSeconds)) return false;
        deadline = now + durationSeconds;
        state = State.FILLING;
        status = "Timed fill in progress - pressure unmeasured";
        return true;
    }

    public boolean requestPressureFill(double now, FillPreset requestedPreset, double pressurePsi) {
        if (state != State.EMPTY || requestedPreset == null) return false;
        if (!pressureConfigurationReady()) {
            status = "Fill blocked: hardware/sensor/pressure calibration not verified";
            return false;
        }
        if (!Double.isFinite(now) || !checkPressure(pressurePsi)) return false;
        if (pressurePsi > pressureSettings.target(requestedPreset) + pressureSettings.tolerancePsi()) {
            fault("Chamber pressure exceeds requested preset");
            return false;
        }
        beginPressureFill(now, requestedPreset, pressurePsi);
        return true;
    }

    private void beginPressureFill(double now, FillPreset selectedPreset, double pressurePsi) {
        preset = selectedPreset;
        lastPressure = pressurePsi;
        deadline = now + pressureSettings.fillTimeoutSeconds();
        state = State.FILLING;
        status = "Filling to calibrated " + preset + " pressure";
        if (pressurePsi >= getTargetPsi()) beginSettling(now);
    }

    public boolean requestFire(double now, double encoderCount) {
        return requestFire(now, encoderCount, lastPressure);
    }

    public boolean requestFire(double now, double encoderCount, double pressurePsi) {
        if (state != State.FILLED || !hardwareVerified) return false;
        if (pressureSettings != null) {
            if (!pressureConfigurationReady() || !checkPressure(pressurePsi)
                    || !stoppedPositionValid(encoderCount)) return false;
            if (!inReadyBand(pressurePsi)) {
                fault("Pressure outside ready range");
                return false;
            }
        }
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
        emptySince = Double.NaN;
        deadline = now + fireTimeoutSeconds;
        state = State.FIRING;
        status = "Firing one half turn";
        return true;
    }

    public void update(double now, double encoderCount, boolean active) {
        update(now, encoderCount, Double.NaN, active);
    }

    public void update(double now, double encoderCount, double pressurePsi, boolean active) {
        if (!active) {
            abort();
            return;
        }
        if (state == State.FAULT) return;
        if (pressureSettings != null) {
            if (!pressureConfigurationReady()) {
                abort();
                status = "Fill/fire blocked: hardware/sensor/pressure calibration not verified";
                return;
            }
            if (!checkPressure(pressurePsi)) return;
            lastPressure = pressurePsi;
            if (state != State.FIRING && !stoppedPositionValid(encoderCount)) return;
        }
        if (!Double.isFinite(now)) {
            fault("Invalid timestamp");
            return;
        }
        switch (state) {
            case FILLING:
                if (pressureSettings == null) {
                    if (now >= deadline) {
                        state = State.FILLED;
                        status = "Timed fill complete - pressure unmeasured";
                    }
                } else if (now >= deadline) {
                    fault("Fill time limit exceeded");
                } else if (pressurePsi >= getTargetPsi()) {
                    beginSettling(now);
                }
                break;
            case SETTLING:
                if (!inReadyBand(pressurePsi)) {
                    fault("Pressure did not settle within ready range");
                } else if (now - settleStarted >= pressureSettings.settleSeconds()) {
                    state = State.FILLED;
                    if (calibrationValid()) {
                        readySequence++;
                        status = "Ready - pressure and firing calibration verified";
                    } else {
                        status = "Pressure reached - firing calibration required";
                    }
                }
                break;
            case FILLED:
                if (pressureSettings != null && !inReadyBand(pressurePsi)) {
                    fault("Pressure left ready range - no automatic top-off");
                }
                break;
            case FIRING:
                if (pressureSettings != null) observeEmpty(now, pressurePsi);
                updateFiring(now, encoderCount);
                break;
            case VERIFYING_DISCHARGE:
                observeEmpty(now, pressurePsi);
                if (now >= deadline) {
                    fault("Discharge not confirmed before time limit");
                } else if (Double.isFinite(emptySince)
                        && now - emptySince >= pressureSettings.emptyConfirmSeconds()) {
                    state = State.EMPTY;
                    status = "Shot discharged - manual fill required";
                    if (mode == Mode.AUTO) beginPressureFill(now, preset, pressurePsi);
                }
                break;
            default:
                break;
        }
    }

    private void beginSettling(double now) {
        state = State.SETTLING;
        settleStarted = now;
        status = "Fill closed - verifying settled pressure";
    }

    private void observeEmpty(double now, double pressurePsi) {
        if (pressurePsi <= pressureSettings.emptyPsi()) {
            if (!Double.isFinite(emptySince)) emptySince = now;
        } else {
            emptySince = Double.NaN;
        }
    }

    private void updateFiring(double now, double encoderCount) {
        if (!Double.isFinite(encoderCount)) {
            fault("Invalid encoder reading");
        } else if (now >= deadline) {
            fault("Firing time limit exceeded");
        } else {
            double progress = (encoderCount - fireStartCount) * encoderDirection;
            if (progress < lastProgress - 1) {
                fault("Encoder moved in the wrong direction");
            } else if (progress >= countsPerTriggerRevolution / 2.0) {
                if (pressureSettings == null) {
                    state = State.EMPTY;
                    status = "Trigger cycle complete - refill required";
                } else {
                    expectedStopCount = fireStartCount
                            + encoderDirection * countsPerTriggerRevolution / 2.0;
                    if (!stoppedPositionValid(encoderCount)) return;
                    emptySince = lastPressure <= pressureSettings.emptyPsi() ? now : Double.NaN;
                    state = State.VERIFYING_DISCHARGE;
                    deadline = now + pressureSettings.dischargeTimeoutSeconds();
                    status = "Trigger stopped - confirming chamber discharge";
                }
            } else {
                if (progress > lastProgress) {
                    lastProgress = progress;
                    lastProgressTime = now;
                }
                if (now - lastProgressTime >= stallTimeoutSeconds) fault("No forward encoder progress");
            }
        }
    }

    /** Stop, disarm Auto, and never resume. Uncertain firing/discharge requires physical inspection. */
    public void abort() {
        mode = Mode.MANUAL;
        if (state == State.FAULT) return;
        if (state == State.FIRING || state == State.VERIFYING_DISCHARGE) {
            fault("Firing/discharge interrupted - inspect/re-index before robot-code restart");
        } else {
            state = State.EMPTY;
            status = hardwareVerified ? "Stopped - initial fill required"
                    : "Fill/fire blocked: hardware not verified";
        }
    }

    private boolean pressureConfigurationReady() {
        return hardwareVerified && pressureSettings != null && pressureSettings.valid();
    }

    private boolean checkPressure(double pressurePsi) {
        if (!Double.isFinite(pressurePsi) || pressurePsi < 0) {
            fault("Invalid pressure sensor reading");
            return false;
        }
        if (pressurePsi > pressureSettings.maximumPsi()) {
            fault("Pressure exceeds configured maximum");
            return false;
        }
        return true;
    }

    private boolean inReadyBand(double pressurePsi) {
        return Math.abs(pressurePsi - getTargetPsi()) <= pressureSettings.tolerancePsi();
    }

    private boolean stoppedPositionValid(double encoderCount) {
        if (!Double.isFinite(expectedStopCount)) return true;
        if (!Double.isFinite(encoderCount)
                || Math.abs(encoderCount - expectedStopCount) > stoppedToleranceCounts) {
            fault("Stopped trigger moved or encoder is invalid - refill blocked");
            return false;
        }
        return true;
    }

    private boolean calibrationValid() {
        return Double.isFinite(countsPerTriggerRevolution) && countsPerTriggerRevolution >= 2
                && (encoderDirection == 1 || encoderDirection == -1)
                && Double.isFinite(fireOutput) && fireOutput > 0 && fireOutput <= 1
                && Double.isFinite(fireTimeoutSeconds) && fireTimeoutSeconds > 0
                && Double.isFinite(stallTimeoutSeconds) && stallTimeoutSeconds > 0
                && stallTimeoutSeconds <= fireTimeoutSeconds
                && Double.isFinite(stoppedToleranceCounts) && stoppedToleranceCounts >= 0
                && stoppedToleranceCounts < countsPerTriggerRevolution / 2.0;
    }

    private void fault(String reason) { state = State.FAULT; status = reason; }
    public State getState() { return state; }
    public Mode getMode() { return mode; }
    public String getStatus() { return status; }
    public boolean isPressureControlled() { return pressureSettings != null; }
    public boolean isCycleActive() {
        return state == State.FILLING || state == State.SETTLING || state == State.FIRING
                || state == State.VERIFYING_DISCHARGE;
    }
    public int getReadySequence() { return readySequence; }
    public double getTargetPsi() { return pressureSettings == null ? Double.NaN : pressureSettings.target(preset); }
    public double getFillOutput() { return state == State.FILLING ? 1.0 : 0.0; }
    public double getFireOutput() { return state == State.FIRING ? fireOutput : 0.0; }
}
