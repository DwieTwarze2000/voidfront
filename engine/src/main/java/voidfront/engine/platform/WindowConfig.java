package voidfront.engine.platform;

import java.util.Objects;

/**
 * Settings used to create a {@link Window}.
 *
 * @param title  window title
 * @param width  windowed width in screen coordinates (also restored when leaving fullscreen)
 * @param height windowed height in screen coordinates
 * @param mode   windowed or fullscreen at startup
 * @param vsync  whether buffer swaps wait for the monitor's vertical refresh
 */
public record WindowConfig(String title, int width, int height, WindowMode mode, boolean vsync) {

    public WindowConfig {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(mode, "mode");
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Window size must be positive, got " + width + "x" + height);
        }
    }

    /** A 1280x720 window with vsync on. */
    public static WindowConfig defaults(String title) {
        return new WindowConfig(title, 1280, 720, WindowMode.WINDOWED, true);
    }
}
