// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Replaces org.lwjgl.glfw.GLFWKeyCallback. The GUI manager keeps "Minecraft's key callback" and
// calls it for keys the GUI does not want; FORWARD just records that so the key press continues
// into Minecraft's KeyboardHandler (see CompatInputMixins).
package net.spectre.client.compat;

public class GlfwKeyCallback implements GlfwKeyCallbackI {
    public static final GlfwKeyCallback FORWARD = new GlfwKeyCallback();

    public void invoke(long window, int key, int scancode, int action, int mods) {
        ImGuiImplSdl.forwardToMinecraft = true;
    }

    public void free() {}
    public void close() {}
}
