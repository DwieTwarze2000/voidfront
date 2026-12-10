package voidfront.engine.core;

import static java.lang.System.Logger.Level.INFO;

import java.util.Objects;
import voidfront.engine.platform.Window;

/**
 * The main loop: fixed-timestep simulation updates plus rendering as fast as the display allows.
 *
 * <p>Each frame:
 * <ol>
 *   <li>poll window events;</li>
 *   <li>measure real time ({@link Time});</li>
 *   <li>{@link GameLoopHandler#frame frame} once;</li>
 *   <li>{@link GameLoopHandler#update update} as many fixed steps as the elapsed time covers
 *       (often 0 or 1, at most {@link FixedTimestep#maxFrameNanos()} worth);</li>
 *   <li>{@link GameLoopHandler#render render} once with the interpolation alpha, then swap.</li>
 * </ol>
 *
 * <p>The simulation therefore runs at the same rate on every machine, independent of FPS, which
 * deterministic lockstep multiplayer and replays need later. While minimized, updates keep running
 * but rendering stops and the loop sleeps until the next step is due.
 */
public final class GameLoop {

    private static final System.Logger LOG = System.getLogger(GameLoop.class.getName());

    private final Window window;
    private final FixedTimestep timestep;
    private final Time time = new Time();

    public GameLoop(Window window, int ticksPerSecond) {
        this.window = Objects.requireNonNull(window, "window");
        this.timestep = new FixedTimestep(ticksPerSecond);
    }

    /** Runs until the window is asked to close. */
    public void run(GameLoopHandler handler) {
        Objects.requireNonNull(handler, "handler");
        LOG.log(INFO, "Game loop: {0} ticks/s ({1} ms per tick)",
                timestep.stepsPerSecond(), timestep.stepNanos() / 1_000_000.0);

        double stepSeconds = timestep.stepSeconds();
        time.start();
        timestep.reset();

        while (!window.shouldClose()) {
            window.pollEvents();
            time.beginFrame();
            handler.frame(time);

            int steps = timestep.advance(time.deltaNanos());
            for (int i = 0; i < steps; i++) {
                handler.update(stepSeconds);
                time.countTick();
            }

            if (window.isMinimized()) {
                window.waitEvents(timestep.nanosUntilNextStep() / 1e9);
            } else {
                handler.render(timestep.alpha());
                window.swapBuffers();
            }
        }
    }

    public Time time() {
        return time;
    }

    public FixedTimestep timestep() {
        return timestep;
    }
}
