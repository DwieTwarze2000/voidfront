package voidfront.engine;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Checks that the LWJGL native libraries for this platform are on the classpath and load. */
class EngineInfoTest {

    @Test
    void lwjglNativesLoad() {
        assertTrue(EngineInfo.lwjglVersion().startsWith("3."), EngineInfo.lwjglVersion());
    }

    @Test
    void glfwNativeLoads() {
        assertFalse(EngineInfo.glfwVersion().isBlank());
    }
}
