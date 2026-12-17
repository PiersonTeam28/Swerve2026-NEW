package frc.robot.control;

/** One bounded dry-test pulse per release-and-press gesture; no pressure/fill logic. */
public final class DryEncoderJog {
    private boolean released;
    private boolean running;
    private boolean faulted;
    private double started;
    private double startCount;
    private String status = "Disabled";
    public void update(double now, double count, boolean active, boolean arm, boolean jog, boolean stop) {
        if (!active) {
            running = false; released = false; faulted = false;
            status = "Disabled - release both test controls before use";
            return;
        }
        if (!Double.isFinite(now) || !Double.isFinite(count)) {
            faulted = true; running = false; status = "Invalid encoder/time - disable and inspect";
        }
        if (stop) {
            faulted = true; running = false; status = "Back stop - disable before another test";
        }
        if (faulted) return;
        if (!arm && !jog) {
            released = true; running = false; status = "Ready for one dry pulse";
            return;
        }
        if (running) {
            if (!arm || !jog) { running = false; status = "Released - stopped"; return; }
            if (now < started || now - started >= 0.1) {
                running = false;
                if (count == startCount || now < started) {
                    faulted = true; status = "No encoder change/time error - disable and inspect";
                } else status = "Pulse complete - release BOTH controls";
            }
        } else if (released && arm && jog) {
            released = false; running = true; started = now; startCount = count;
            status = "DRY TEST motor pulse";
        }
    }
    public double getOutput() { return running && !faulted ? 0.1 : 0; }
    public boolean isFaulted() { return faulted; }
    public String getStatus() { return status; }
}
