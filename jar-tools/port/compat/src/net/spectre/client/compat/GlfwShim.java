// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// The few GLFW functions the client calls, re-done on top of Minecraft 26.3 / SDL3. The jar's
// references to org.lwjgl.glfw.GLFW are pointed here when the 26.3 jar is built (port/mc26.3.map).
// Key and button numbers stay in GLFW form on this side.
package net.spectre.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDLVideo;

public final class GlfwShim {
    private GlfwShim() {}

    public static final int GLFW_FOCUSED = 0x00020001;

    public static int glfwGetKey(long window, int key) {
        int sdl = Keys.glfwToSdl(key);
        return sdl > 0 && InputConstants.isKeyDown(sdl) ? 1 : 0;
    }

    public static int glfwGetMouseButton(long window, int button) {
        int mask;
        try {
            mask = SDLMouse.SDL_GetMouseState((java.nio.FloatBuffer) null, (java.nio.FloatBuffer) null);
        } catch (Throwable t) {
            var mh = Minecraft.getInstance().mouseHandler;
            return switch (button) {
                case 0 -> mh.isLeftPressed() ? 1 : 0;
                case 1 -> mh.isRightPressed() ? 1 : 0;
                case 2 -> mh.isMiddlePressed() ? 1 : 0;
                default -> 0;
            };
        }
        int sdl = Keys.buttonGlfwToSdl(button);
        return (mask & (1 << (sdl - 1))) != 0 ? 1 : 0;
    }

    public static void glfwGetCursorPos(long window, double[] x, double[] y) {
        var mh = Minecraft.getInstance().mouseHandler;
        if (x != null && x.length > 0) x[0] = mh.xpos();
        if (y != null && y.length > 0) y[0] = mh.ypos();
    }

    public static String glfwGetKeyName(int key, int scancode) {
        int sdl = Keys.glfwToSdl(key);
        if (sdl <= 0) return null;
        try {
            String s = InputConstants.Type.KEYBOARD.getOrCreate(sdl).getDisplayName().getString();
            return s != null && s.codePointCount(0, s.length()) == 1 ? s.toLowerCase(java.util.Locale.ROOT) : null;
        } catch (Throwable t) {
            return null;
        }
    }

    public static int glfwGetPlatform() { return 0; }

    public static int glfwGetWindowAttrib(long window, int attrib) {
        if (attrib == GLFW_FOCUSED) return Minecraft.getInstance().getWindow().isFocused() ? 1 : 0;
        return 0;
    }

    public static long glfwGetWindowMonitor(long window) { return 0L; }
    public static void glfwSetWindowAttrib(long window, int attrib, int value) {}
    public static void glfwSetWindowMonitor(long window, long monitor, int x, int y, int w, int h, int refresh) {}

    /** The GUI manager asks for Minecraft's key callback once so it can hand keys back; see GlfwKeyCallback. */
    public static GlfwKeyCallback glfwSetKeyCallback(long window, GlfwKeyCallbackI cb) {
        return cb == null ? GlfwKeyCallback.FORWARD : null;
    }

    public static GlfwMonitorCallback glfwSetMonitorCallback(GlfwMonitorCallbackI cb) { return null; }

    /** Native Win32 window handle of the game window (used by the stream overlay). */
    public static long glfwGetWin32Window(long window) {
        try {
            Window w = Minecraft.getInstance().getWindow();
            int props = SDLVideo.SDL_GetWindowProperties(w.handle());
            return SDLProperties.SDL_GetPointerProperty(props, SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0L);
        } catch (Throwable t) {
            return 0L;
        }
    }
}
