// Doglover Client 26.3 port (GPL-3.0-only, like Spectre). Replaces org.lwjgl.glfw.GLFWMonitorCallback(I).
package net.spectre.client.compat;

public class GlfwMonitorCallback implements GlfwMonitorCallbackI {
    public void invoke(long monitor, int event) {}
    public void free() {}
}
