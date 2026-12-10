package voidfront.engine.core;

/**
 * What a program (sandbox, editor, game) plugs into the {@link GameLoop}.
 *
 * <p>Per frame the loop calls {@link #frame}, then {@link #update} zero or more times, then
 * {@link #render} once.
 */
public interface GameLoopHandler {

    /**
     * Called once per frame after window events were polled and before any update. Use it for
     * per-frame, real-time work: reacting to input, resizing the viewport, UI, statistics.
     */
    default void frame(Time time) {
    }

    /**
     * Advances the simulation by exactly one fixed step. {@code stepSeconds} is the same every
     * call (1 / ticks per second). Never read real time in here.
     */
    void update(double stepSeconds);

    /**
     * Draws the current state. Not called while the window is minimized.
     *
     * @param alpha how far real time is between the previous update (0) and the next one (1).
     *              Draw {@code previous + (current - previous) * alpha} for smooth motion at
     *              any frame rate.
     */
    void render(double alpha);
}
