// Doglover Client 26.3 port (GPL-3.0-only, like Spectre). Replaces org.lwjgl.glfw.GLFWMonitorCallbackI.
package net.spectre.client.compat;

public interface GlfwMonitorCallbackI {
    void invoke(long monitor, int event);
}
