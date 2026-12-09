package voidfront.sandbox;

import voidfront.engine.EngineInfo;

/** Test app that shows each engine feature as it lands. For now it only proves the natives load. */
public final class SandboxApp {

    // Temporary: replaced by SLF4J when the logging item of Stage 1 is done.
    private static final System.Logger LOG = System.getLogger(SandboxApp.class.getName());

    private SandboxApp() {
    }

    public static void main(String[] args) {
        LOG.log(System.Logger.Level.INFO, "Java {0} ({1})", Runtime.version(), System.getProperty("java.vendor"));
        LOG.log(System.Logger.Level.INFO, "LWJGL {0}", EngineInfo.lwjglVersion());
        LOG.log(System.Logger.Level.INFO, "GLFW {0}", EngineInfo.glfwVersion());
    }
}
