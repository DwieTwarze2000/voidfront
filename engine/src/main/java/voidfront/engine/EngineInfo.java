package voidfront.engine;

import org.lwjgl.Version;
import org.lwjgl.glfw.GLFW;

/** Version information about the engine's native dependencies, used for startup logging. */
public final class EngineInfo {

    private EngineInfo() {
    }

    /** LWJGL version, e.g. "3.4.3+5". Loads the LWJGL core native library. */
    public static String lwjglVersion() {
        return Version.getVersion();
    }

    /** GLFW version string from the native library. Safe to call before glfwInit. */
    public static String glfwVersion() {
        return GLFW.glfwGetVersionString();
    }
}
