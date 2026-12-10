package voidfront.engine.core;

/**
 * Turns variable frame times into a whole number of fixed simulation steps.
 *
 * <p>Each frame, the elapsed real time is added to an accumulator. Every full step's worth of time
 * in it becomes one simulation update. The leftover fraction of a step is the interpolation
 * {@link #alpha() alpha}, which the renderer uses to draw between the previous and current
 * simulation state.
 *
 * <p>Time is kept in integer nanoseconds, so it never drifts the way a float accumulator does. A
 * long frame (window drag, breakpoint, loading hitch) is clamped to {@link #maxFrameNanos()}. That
 * way the simulation slows down for a moment instead of trying to catch up with hundreds of
 * updates at once (the "spiral of death").
 */
public final class FixedTimestep {

    /** Longest frame time that is fed into the simulation. Anything longer is dropped. */
    public static final long DEFAULT_MAX_FRAME_NANOS = 250_000_000L; // 0.25 s

    private final int stepsPerSecond;
    private final long stepNanos;
    private final long maxFrameNanos;
    private long accumulatorNanos;

    public FixedTimestep(int stepsPerSecond) {
        this(stepsPerSecond, DEFAULT_MAX_FRAME_NANOS);
    }

    public FixedTimestep(int stepsPerSecond, long maxFrameNanos) {
        if (stepsPerSecond <= 0) {
            throw new IllegalArgumentException("stepsPerSecond must be positive, got " + stepsPerSecond);
        }
        this.stepsPerSecond = stepsPerSecond;
        this.stepNanos = 1_000_000_000L / stepsPerSecond;
        if (maxFrameNanos < stepNanos) {
            throw new IllegalArgumentException("maxFrameNanos must be at least one step (" + stepNanos + " ns)");
        }
        this.maxFrameNanos = maxFrameNanos;
    }

    /**
     * Adds one frame's elapsed time and returns how many fixed steps to run now.
     *
     * @param frameNanos real time since the previous frame. Negative values count as 0, values
     *                   above {@link #maxFrameNanos()} are clamped.
     */
    public int advance(long frameNanos) {
        accumulatorNanos += Math.clamp(frameNanos, 0L, maxFrameNanos);
        int steps = (int) (accumulatorNanos / stepNanos);
        accumulatorNanos -= steps * stepNanos;
        return steps;
    }

    /** How far the leftover time is into the next step, from 0 (inclusive) to 1 (exclusive). */
    public double alpha() {
        return (double) accumulatorNanos / stepNanos;
    }

    /** Real time left until the next step is due. */
    public long nanosUntilNextStep() {
        return stepNanos - accumulatorNanos;
    }

    /** Drops the leftover time, e.g. after loading a map. */
    public void reset() {
        accumulatorNanos = 0;
    }

    public int stepsPerSecond() {
        return stepsPerSecond;
    }

    /** Length of one step in nanoseconds. */
    public long stepNanos() {
        return stepNanos;
    }

    /** Length of one step in seconds. Every simulation update advances exactly this much time. */
    public double stepSeconds() {
        return stepNanos / 1e9;
    }

    public long maxFrameNanos() {
        return maxFrameNanos;
    }
}
