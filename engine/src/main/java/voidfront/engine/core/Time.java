package voidfront.engine.core;

import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Frame timing: delta time, total time, and FPS / frame-time / tick-rate statistics.
 *
 * <p>Statistics are averaged over {@link #STATS_INTERVAL_NANOS} so the numbers are readable rather
 * than flickering every frame. {@link #statsUpdated()} is true on the frame they change.
 *
 * <p>This is <em>real</em> (wall-clock) time for rendering, UI and statistics only. The simulation
 * never reads it: it only advances in fixed steps (see {@link FixedTimestep}).
 */
public final class Time {

    /** How often FPS, frame time and TPS are recalculated. */
    public static final long STATS_INTERVAL_NANOS = 500_000_000L; // 0.5 s

    private final LongSupplier clock;

    private long startNanos;
    private long lastFrameNanos;
    private long deltaNanos;
    private long frameCount;
    private long tickCount;

    // Current statistics window
    private long windowStartNanos;
    private int windowFrames;
    private int windowTicks;
    private long windowDeltaSumNanos;
    private long windowDeltaMaxNanos;

    // Last finished statistics window
    private double fps;
    private double tps;
    private double frameTimeAvgMs;
    private double frameTimeMaxMs;
    private boolean statsUpdated;

    /** Uses {@link System#nanoTime()}. */
    public Time() {
        this(System::nanoTime);
    }

    /** Uses the given nanosecond clock. For tests. */
    Time(LongSupplier clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
        start();
    }

    /** Restarts all timing from now. Call right before the first frame. */
    public void start() {
        long now = clock.getAsLong();
        startNanos = now;
        lastFrameNanos = now;
        windowStartNanos = now;
        deltaNanos = 0;
        frameCount = 0;
        tickCount = 0;
        windowFrames = 0;
        windowTicks = 0;
        windowDeltaSumNanos = 0;
        windowDeltaMaxNanos = 0;
        fps = 0;
        tps = 0;
        frameTimeAvgMs = 0;
        frameTimeMaxMs = 0;
        statsUpdated = false;
    }

    /** Marks the start of a new frame: measures the delta since the last one and updates statistics. */
    public void beginFrame() {
        long now = clock.getAsLong();
        deltaNanos = Math.max(0, now - lastFrameNanos);
        lastFrameNanos = now;
        frameCount++;

        windowFrames++;
        windowDeltaSumNanos += deltaNanos;
        windowDeltaMaxNanos = Math.max(windowDeltaMaxNanos, deltaNanos);

        long windowNanos = now - windowStartNanos;
        statsUpdated = windowNanos >= STATS_INTERVAL_NANOS;
        if (statsUpdated) {
            double windowSeconds = windowNanos / 1e9;
            fps = windowFrames / windowSeconds;
            tps = windowTicks / windowSeconds;
            frameTimeAvgMs = windowDeltaSumNanos / 1e6 / windowFrames;
            frameTimeMaxMs = windowDeltaMaxNanos / 1e6;

            windowStartNanos = now;
            windowFrames = 0;
            windowTicks = 0;
            windowDeltaSumNanos = 0;
            windowDeltaMaxNanos = 0;
        }
    }

    /** Counts one fixed simulation step. Called by the game loop. */
    public void countTick() {
        tickCount++;
        windowTicks++;
    }

    /** Real time since the previous frame, in nanoseconds (not clamped). */
    public long deltaNanos() {
        return deltaNanos;
    }

    /** Real time since the previous frame, in seconds (not clamped). */
    public double deltaSeconds() {
        return deltaNanos / 1e9;
    }

    /** Real time since {@link #start()}, in seconds. */
    public double totalSeconds() {
        return (lastFrameNanos - startNanos) / 1e9;
    }

    /** Frames started since {@link #start()}. */
    public long frameCount() {
        return frameCount;
    }

    /** Simulation steps run since {@link #start()}. */
    public long tickCount() {
        return tickCount;
    }

    /** Frames per second over the last statistics window. */
    public double fps() {
        return fps;
    }

    /** Simulation steps per second over the last statistics window. */
    public double tps() {
        return tps;
    }

    /** Average frame time in milliseconds over the last statistics window. */
    public double frameTimeAvgMs() {
        return frameTimeAvgMs;
    }

    /** Longest frame in milliseconds during the last statistics window. Shows stutters the average hides. */
    public double frameTimeMaxMs() {
        return frameTimeMaxMs;
    }

    /** True on the frame where fps/tps/frame-time were just recalculated. */
    public boolean statsUpdated() {
        return statsUpdated;
    }
}
