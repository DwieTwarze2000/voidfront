package voidfront.engine.platform;

import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;
import static java.lang.System.Logger.Level.WARNING;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11C.GL_RENDERER;
import static org.lwjgl.opengl.GL11C.GL_VENDOR;
import static org.lwjgl.opengl.GL11C.GL_VERSION;
import static org.lwjgl.opengl.GL11C.glGetString;
import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.system.MemoryUtil.NULL;

import java.nio.IntBuffer;
import java.util.Objects;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.Callbacks;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryStack;

/**
 * The game window and its OpenGL 4.1 core context.
 *
 * <p>A Window owns the GLFW library: creating it initializes GLFW, closing it destroys the window
 * and terminates GLFW. Only one Window can exist at a time. All methods must be called from the
 * main thread, which also owns the OpenGL context.
 *
 * <p>Rendering must use the <em>framebuffer</em> size (pixels), not the window size (screen
 * coordinates). The two differ on high-DPI displays.
 */
public final class Window implements AutoCloseable {

    private static final System.Logger LOG = System.getLogger(Window.class.getName());

    private static final int GL_MAJOR = 4;
    private static final int GL_MINOR = 1;

    private static boolean instanceExists;

    private final GLFWErrorCallback errorCallback;
    private long handle = NULL;
    private boolean closed;

    private WindowMode mode;
    private boolean vsync;

    private int framebufferWidth;
    private int framebufferHeight;
    private boolean framebufferResized;

    // Last windowed position and size, restored when leaving fullscreen.
    private int windowedX;
    private int windowedY;
    private int windowedWidth;
    private int windowedHeight;

    /**
     * Creates the window, makes its OpenGL context current on this thread and shows it.
     *
     * @throws IllegalStateException if GLFW can't start or the GPU/driver has no OpenGL 4.1 core support
     */
    public Window(WindowConfig config) {
        Objects.requireNonNull(config, "config");
        if (instanceExists) {
            throw new IllegalStateException("Only one Window can exist at a time");
        }

        errorCallback = GLFWErrorCallback.create((error, description) -> LOG.log(ERROR,
                "GLFW error 0x{0}: {1}", Integer.toHexString(error), GLFWErrorCallback.getDescription(description)));
        glfwSetErrorCallback(errorCallback);
        if (!glfwInit()) {
            glfwSetErrorCallback(null);
            errorCallback.free();
            throw new IllegalStateException("Unable to initialize GLFW");
        }
        instanceExists = true;

        try {
            create(config);
        } catch (RuntimeException e) {
            destroy();
            throw e;
        }
    }

    private void create(WindowConfig config) {
        glfwDefaultWindowHints();
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE); // shown once positioned
        glfwWindowHint(GLFW_RESIZABLE, GLFW_TRUE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, GL_MAJOR);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, GL_MINOR);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
        glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_TRUE); // required on macOS

        long primary = glfwGetPrimaryMonitor();
        GLFWVidMode video = videoMode(primary);

        // Center the windowed rectangle on the primary monitor.
        windowedWidth = config.width();
        windowedHeight = config.height();
        try (MemoryStack stack = stackPush()) {
            IntBuffer mx = stack.mallocInt(1);
            IntBuffer my = stack.mallocInt(1);
            glfwGetMonitorPos(primary, mx, my);
            windowedX = mx.get(0) + Math.max(0, (video.width() - windowedWidth) / 2);
            windowedY = my.get(0) + Math.max(0, (video.height() - windowedHeight) / 2);
        }

        mode = config.mode();
        boolean fullscreen = mode == WindowMode.FULLSCREEN;
        if (fullscreen) {
            glfwWindowHint(GLFW_REFRESH_RATE, video.refreshRate());
        }
        handle = glfwCreateWindow(
                fullscreen ? video.width() : windowedWidth,
                fullscreen ? video.height() : windowedHeight,
                config.title(),
                fullscreen ? primary : NULL,
                NULL);
        if (handle == NULL) {
            throw new IllegalStateException("Could not create a window with an OpenGL " + GL_MAJOR + "." + GL_MINOR
                    + " core context. Update the GPU driver, or check the GPU supports OpenGL " + GL_MAJOR + "." + GL_MINOR + ".");
        }
        if (!fullscreen) {
            glfwSetWindowPos(handle, windowedX, windowedY);
        }

        glfwSetFramebufferSizeCallback(handle, (window, width, height) -> {
            framebufferWidth = width;
            framebufferHeight = height;
            framebufferResized = true;
        });
        try (MemoryStack stack = stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            glfwGetFramebufferSize(handle, w, h);
            framebufferWidth = w.get(0);
            framebufferHeight = h.get(0);
        }
        framebufferResized = true; // so the first frame sets the viewport

        glfwMakeContextCurrent(handle);
        GL.createCapabilities();
        setVsync(config.vsync());
        logContextInfo();

        glfwShowWindow(handle);
    }

    private static void logContextInfo() {
        String renderer = glGetString(GL_RENDERER);
        LOG.log(INFO, "OpenGL {0} | {1} | {2}", glGetString(GL_VERSION), renderer, glGetString(GL_VENDOR));
        if (renderer != null && renderer.toLowerCase().contains("intel")) {
            LOG.log(WARNING, "Running on the integrated Intel GPU. For the dedicated GPU, set java.exe to "
                    + "\"High performance\" in Windows Settings > System > Display > Graphics.");
        }
    }

    // ---- Per-frame -------------------------------------------------------------------------

    /** Processes pending window and input events. Callbacks run inside this call. */
    public void pollEvents() {
        glfwPollEvents();
    }

    /** Sleeps until at least one event arrives or {@code timeoutSeconds} pass. Used while minimized. */
    public void waitEvents(double timeoutSeconds) {
        if (timeoutSeconds > 0) {
            glfwWaitEventsTimeout(timeoutSeconds);
        } else {
            glfwPollEvents();
        }
    }

    /** Presents the frame that was just rendered. */
    public void swapBuffers() {
        glfwSwapBuffers(handle);
    }

    public boolean shouldClose() {
        return glfwWindowShouldClose(handle);
    }

    /** Asks the main loop to exit, as if the user closed the window. */
    public void requestClose() {
        glfwSetWindowShouldClose(handle, true);
    }

    // ---- Framebuffer size ------------------------------------------------------------------

    /** Framebuffer width in pixels. 0 while minimized. */
    public int framebufferWidth() {
        return framebufferWidth;
    }

    /** Framebuffer height in pixels. 0 while minimized. */
    public int framebufferHeight() {
        return framebufferHeight;
    }

    /**
     * Returns true once after the framebuffer size changed (including the first frame), then
     * false until the next change. Use it to update the viewport and projection.
     */
    public boolean consumeFramebufferResize() {
        boolean resized = framebufferResized;
        framebufferResized = false;
        return resized;
    }

    /** True while the window is minimized (framebuffer is 0x0). Skip rendering then. */
    public boolean isMinimized() {
        return framebufferWidth == 0 || framebufferHeight == 0;
    }

    // ---- Vsync ---------------------------------------------------------------------------

    public boolean isVsync() {
        return vsync;
    }

    /** Turns vsync on (swaps wait for the monitor refresh) or off (render as fast as possible). */
    public void setVsync(boolean enabled) {
        vsync = enabled;
        glfwSwapInterval(enabled ? 1 : 0);
    }

    // ---- Windowed / fullscreen -------------------------------------------------------------

    public WindowMode mode() {
        return mode;
    }

    public void toggleFullscreen() {
        setMode(mode == WindowMode.FULLSCREEN ? WindowMode.WINDOWED : WindowMode.FULLSCREEN);
    }

    /**
     * Switches between windowed and fullscreen. Fullscreen uses the monitor the window is on, at
     * that monitor's current resolution and refresh rate. Going back to windowed restores the
     * previous position and size.
     */
    public void setMode(WindowMode newMode) {
        Objects.requireNonNull(newMode, "newMode");
        if (newMode == mode) {
            return;
        }
        if (newMode == WindowMode.FULLSCREEN) {
            saveWindowedRect();
            long monitor = currentMonitor();
            GLFWVidMode video = videoMode(monitor);
            glfwSetWindowMonitor(handle, monitor, 0, 0, video.width(), video.height(), video.refreshRate());
            LOG.log(INFO, "Fullscreen {0}x{1} @ {2} Hz", video.width(), video.height(), video.refreshRate());
        } else {
            glfwSetWindowMonitor(handle, NULL, windowedX, windowedY, windowedWidth, windowedHeight, GLFW_DONT_CARE);
            LOG.log(INFO, "Windowed {0}x{1}", windowedWidth, windowedHeight);
        }
        mode = newMode;
        setVsync(vsync); // some drivers reset the swap interval on a mode change
    }

    private void saveWindowedRect() {
        try (MemoryStack stack = stackPush()) {
            IntBuffer a = stack.mallocInt(1);
            IntBuffer b = stack.mallocInt(1);
            glfwGetWindowPos(handle, a, b);
            windowedX = a.get(0);
            windowedY = b.get(0);
            glfwGetWindowSize(handle, a, b);
            windowedWidth = a.get(0);
            windowedHeight = b.get(0);
        }
    }

    /** The monitor containing the window's center, or the primary monitor. */
    private long currentMonitor() {
        try (MemoryStack stack = stackPush()) {
            IntBuffer a = stack.mallocInt(1);
            IntBuffer b = stack.mallocInt(1);
            glfwGetWindowPos(handle, a, b);
            int x = a.get(0);
            int y = b.get(0);
            glfwGetWindowSize(handle, a, b);
            int centerX = x + a.get(0) / 2;
            int centerY = y + b.get(0) / 2;

            PointerBuffer monitors = glfwGetMonitors();
            if (monitors != null) {
                for (int i = 0; i < monitors.limit(); i++) {
                    long monitor = monitors.get(i);
                    GLFWVidMode video = glfwGetVideoMode(monitor);
                    if (video == null) {
                        continue;
                    }
                    glfwGetMonitorPos(monitor, a, b);
                    if (centerX >= a.get(0) && centerX < a.get(0) + video.width()
                            && centerY >= b.get(0) && centerY < b.get(0) + video.height()) {
                        return monitor;
                    }
                }
            }
        }
        return glfwGetPrimaryMonitor();
    }

    private static GLFWVidMode videoMode(long monitor) {
        GLFWVidMode video = monitor == NULL ? null : glfwGetVideoMode(monitor);
        if (video == null) {
            throw new IllegalStateException("No monitor video mode available");
        }
        return video;
    }

    // ---- Misc ----------------------------------------------------------------------------

    public void setTitle(String title) {
        glfwSetWindowTitle(handle, title);
    }

    /** Raw GLFW window handle, for code that registers its own GLFW callbacks (input). */
    public long handle() {
        return handle;
    }

    /** Destroys the window and OpenGL context and terminates GLFW. Safe to call twice. */
    @Override
    public void close() {
        if (!closed) {
            destroy();
        }
    }

    private void destroy() {
        closed = true;
        if (handle != NULL) {
            Callbacks.glfwFreeCallbacks(handle);
            GL.setCapabilities(null);
            glfwMakeContextCurrent(NULL);
            glfwDestroyWindow(handle);
            handle = NULL;
        }
        glfwTerminate();
        glfwSetErrorCallback(null);
        errorCallback.free();
        instanceExists = false;
    }
}
