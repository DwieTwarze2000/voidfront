package voidfront.sandbox;

import static org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_F11;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_I;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_V;
import static org.lwjgl.glfw.GLFW.GLFW_PRESS;
import static org.lwjgl.glfw.GLFW.glfwSetKeyCallback;
import static org.lwjgl.opengl.GL11C.GL_COLOR_BUFFER_BIT;
import static org.lwjgl.opengl.GL11C.GL_SCISSOR_TEST;
import static org.lwjgl.opengl.GL11C.glClear;
import static org.lwjgl.opengl.GL11C.glClearColor;
import static org.lwjgl.opengl.GL11C.glDisable;
import static org.lwjgl.opengl.GL11C.glEnable;
import static org.lwjgl.opengl.GL11C.glScissor;
import static org.lwjgl.opengl.GL11C.glViewport;

import java.util.Locale;
import voidfront.engine.EngineInfo;
import voidfront.engine.core.GameLoop;
import voidfront.engine.core.GameLoopHandler;
import voidfront.engine.core.Time;
import voidfront.engine.platform.Window;
import voidfront.engine.platform.WindowConfig;
import voidfront.engine.platform.WindowMode;

/**
 * Test app that shows each engine feature as it lands.
 *
 * <p>Current features: window, game loop and timing.
 * <ul>
 *   <li>The simulation runs at {@value #TICKS_PER_SECOND} ticks/s and moves a box back and forth.</li>
 *   <li>Rendering interpolates between the last two simulation states, so the box moves smoothly
 *       at any FPS. Press I to turn interpolation off and see the raw 20 Hz steps.</li>
 *   <li>The title shows FPS, average and worst frame time, and measured ticks/s.</li>
 * </ul>
 * Sandbox-only dev keys (temporary until the Input item): F11 fullscreen, V vsync, I interpolation, Esc quit.
 */
public final class SandboxApp implements GameLoopHandler {

    // Temporary: replaced by SLF4J when the logging item of Stage 1 is done.
    private static final System.Logger LOG = System.getLogger(SandboxApp.class.getName());

    private static final String TITLE = "VOIDFRONT Sandbox";
    private static final int TICKS_PER_SECOND = 20;

    /** Box size as a fraction of the screen. */
    private static final double BOX_SIZE = 0.2;
    /** Box speed in screen widths per second. */
    private static final double BOX_SPEED = 0.6;

    private final Window window;

    // ---- Simulation state (changed only in update) ----
    private double boxX;         // left edge, 0 .. 1 - BOX_SIZE
    private double previousBoxX; // boxX before the last update, for interpolation
    private double boxVelocity = BOX_SPEED;

    // ---- Sandbox controls, set by the key callback and applied in frame() ----
    private boolean toggleFullscreenRequested;
    private boolean toggleVsyncRequested;
    private boolean interpolation = true;

    private SandboxApp(Window window) {
        this.window = window;
    }

    public static void main(String[] args) {
        LOG.log(System.Logger.Level.INFO, "Java {0} ({1})", Runtime.version(), System.getProperty("java.vendor"));
        LOG.log(System.Logger.Level.INFO, "LWJGL {0}", EngineInfo.lwjglVersion());
        LOG.log(System.Logger.Level.INFO, "GLFW {0}", EngineInfo.glfwVersion());

        try (Window window = new Window(WindowConfig.defaults(TITLE))) {
            SandboxApp app = new SandboxApp(window);
            app.installDevKeys();
            new GameLoop(window, TICKS_PER_SECOND).run(app);
        }
        LOG.log(System.Logger.Level.INFO, "Sandbox closed");
    }

    private void installDevKeys() {
        glfwSetKeyCallback(window.handle(), (handle, key, scancode, action, mods) -> {
            if (action != GLFW_PRESS) {
                return;
            }
            switch (key) {
                case GLFW_KEY_ESCAPE -> window.requestClose();
                case GLFW_KEY_F11 -> toggleFullscreenRequested = true;
                case GLFW_KEY_V -> toggleVsyncRequested = true;
                case GLFW_KEY_I -> interpolation = !interpolation;
                default -> { }
            }
        });
    }

    // ---- GameLoopHandler -------------------------------------------------------------------

    @Override
    public void frame(Time time) {
        if (toggleFullscreenRequested) {
            toggleFullscreenRequested = false;
            window.toggleFullscreen();
        }
        if (toggleVsyncRequested) {
            toggleVsyncRequested = false;
            window.setVsync(!window.isVsync());
        }
        if (window.consumeFramebufferResize()) {
            glViewport(0, 0, window.framebufferWidth(), window.framebufferHeight());
        }
        if (time.statsUpdated()) {
            updateTitle(time);
        }
    }

    @Override
    public void update(double stepSeconds) {
        previousBoxX = boxX;
        boxX += boxVelocity * stepSeconds;
        double maxX = 1.0 - BOX_SIZE;
        if (boxX > maxX) {
            boxX = maxX - (boxX - maxX);
            boxVelocity = -BOX_SPEED;
        } else if (boxX < 0) {
            boxX = -boxX;
            boxVelocity = BOX_SPEED;
        }
    }

    @Override
    public void render(double alpha) {
        int width = window.framebufferWidth();
        int height = window.framebufferHeight();
        double x = interpolation ? previousBoxX + (boxX - previousBoxX) * alpha : boxX;

        // Background: deep space blue.
        glClearColor(0.02f, 0.03f, 0.08f, 1f);
        glClear(GL_COLOR_BUFFER_BIT);

        // The moving box, vertically centered.
        int boxWidth = (int) (width * BOX_SIZE);
        int boxHeight = (int) (height * BOX_SIZE);
        glEnable(GL_SCISSOR_TEST);
        glScissor((int) Math.round(x * width), (height - boxHeight) / 2, boxWidth, boxHeight);
        glClearColor(0.15f, 0.35f, 0.75f, 1f);
        glClear(GL_COLOR_BUFFER_BIT);
        glDisable(GL_SCISSOR_TEST);
    }

    private void updateTitle(Time time) {
        window.setTitle(String.format(Locale.ROOT,
                "%s | %dx%d %s | vsync %s | %.0f FPS | %.2f ms (max %.2f) | %.0f TPS | interp %s | F11 V I Esc",
                TITLE,
                window.framebufferWidth(),
                window.framebufferHeight(),
                window.mode() == WindowMode.FULLSCREEN ? "fullscreen" : "windowed",
                window.isVsync() ? "on" : "off",
                time.fps(),
                time.frameTimeAvgMs(),
                time.frameTimeMaxMs(),
                time.tps(),
                interpolation ? "on" : "off"));
    }
}
