// Doglover Client 26.3 port (GPL-3.0-only, like Spectre). Replaces org.lwjgl.glfw.GLFWKeyCallbackI.
package net.spectre.client.compat;

public interface GlfwKeyCallbackI {
    void invoke(long window, int key, int scancode, int action, int mods);
}
