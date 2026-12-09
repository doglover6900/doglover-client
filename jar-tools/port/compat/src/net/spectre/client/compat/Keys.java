// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Minecraft 26.3 moved from GLFW to SDL3, so key numbers changed (A was 65, now 4). The client
// was written with GLFW numbers everywhere, including saved keybinds, so we translate at the edge:
// numbers coming from Minecraft become GLFW numbers, numbers going to Minecraft become SDL ones.
package net.spectre.client.compat;

import imgui.flag.ImGuiKey;

public final class Keys {
    private Keys() {}

    private static final int[] GLFW_TO_SDL = new int[512];
    private static final int[] SDL_TO_GLFW = new int[512];
    private static final int[] GLFW_TO_IMGUI = new int[512];

    private static void map(int glfw, int sdl, int imgui) {
        GLFW_TO_SDL[glfw] = sdl;
        if (SDL_TO_GLFW[sdl] == 0) SDL_TO_GLFW[sdl] = glfw;
        GLFW_TO_IMGUI[glfw] = imgui;
    }

    static {
        for (int i = 0; i < 26; i++) map(65 + i, 4 + i, ImGuiKey.A + i);                       // A..Z
        for (int i = 1; i <= 9; i++) map(48 + i, 29 + i, ImGuiKey._0 + i);                    // 1..9
        map(48, 39, ImGuiKey._0);                                                              // 0
        for (int i = 0; i < 12; i++) map(290 + i, 58 + i, ImGuiKey.F1 + i);                    // F1..F12
        for (int i = 0; i < 12; i++) map(302 + i, 104 + i, ImGuiKey.None);                    // F13..F24
        map(257, 40, ImGuiKey.Enter);
        map(256, 41, ImGuiKey.Escape);
        map(259, 42, ImGuiKey.Backspace);
        map(258, 43, ImGuiKey.Tab);
        map(32, 44, ImGuiKey.Space);
        map(45, 45, ImGuiKey.Minus);
        map(61, 46, ImGuiKey.Equal);
        map(91, 47, ImGuiKey.LeftBracket);
        map(93, 48, ImGuiKey.RightBracket);
        map(92, 49, ImGuiKey.Backslash);
        map(59, 51, ImGuiKey.Semicolon);
        map(39, 52, ImGuiKey.Apostrophe);
        map(96, 53, ImGuiKey.GraveAccent);
        map(44, 54, ImGuiKey.Comma);
        map(46, 55, ImGuiKey.Period);
        map(47, 56, ImGuiKey.Slash);
        map(280, 57, ImGuiKey.CapsLock);
        map(283, 70, ImGuiKey.PrintScreen);
        map(281, 71, ImGuiKey.ScrollLock);
        map(284, 72, ImGuiKey.Pause);
        map(260, 73, ImGuiKey.Insert);
        map(268, 74, ImGuiKey.Home);
        map(266, 75, ImGuiKey.PageUp);
        map(261, 76, ImGuiKey.Delete);
        map(269, 77, ImGuiKey.End);
        map(267, 78, ImGuiKey.PageDown);
        map(262, 79, ImGuiKey.RightArrow);
        map(263, 80, ImGuiKey.LeftArrow);
        map(264, 81, ImGuiKey.DownArrow);
        map(265, 82, ImGuiKey.UpArrow);
        map(282, 83, ImGuiKey.NumLock);
        map(331, 84, ImGuiKey.KeypadDivide);
        map(332, 85, ImGuiKey.KeypadMultiply);
        map(333, 86, ImGuiKey.KeypadSubtract);
        map(334, 87, ImGuiKey.KeypadAdd);
        map(335, 88, ImGuiKey.KeypadEnter);
        for (int i = 1; i <= 9; i++) map(320 + i, 88 + i, ImGuiKey.Keypad0 + i);              // KP1..KP9
        map(320, 98, ImGuiKey.Keypad0);
        map(330, 99, ImGuiKey.KeypadDecimal);
        map(162, 100, ImGuiKey.None);                                                          // non-US backslash
        map(348, 101, ImGuiKey.Menu);
        map(336, 103, ImGuiKey.KeypadEqual);
        map(341, 224, ImGuiKey.LeftCtrl);
        map(340, 225, ImGuiKey.LeftShift);
        map(342, 226, ImGuiKey.LeftAlt);
        map(343, 227, ImGuiKey.LeftSuper);
        map(345, 228, ImGuiKey.RightCtrl);
        map(344, 229, ImGuiKey.RightShift);
        map(346, 230, ImGuiKey.RightAlt);
        map(347, 231, ImGuiKey.RightSuper);
    }

    /** GLFW key number (what the client uses) to SDL scancode (what Minecraft 26.3 uses). */
    public static int glfwToSdl(int key) {
        if (key < 0 || key >= GLFW_TO_SDL.length) return key < 0 ? key : 0;
        return GLFW_TO_SDL[key];
    }

    /** SDL scancode to GLFW key number; unknown keys become -1 (GLFW_KEY_UNKNOWN). */
    public static int sdlToGlfw(int key) {
        if (key <= 0 || key >= SDL_TO_GLFW.length) return -1;
        int g = SDL_TO_GLFW[key];
        return g == 0 ? -1 : g;
    }

    public static int glfwToImGui(int key) {
        return key < 0 || key >= GLFW_TO_IMGUI.length ? ImGuiKey.None : GLFW_TO_IMGUI[key];
    }

    // Mouse buttons: GLFW 0 left, 1 right, 2 middle, 3/4 side; SDL 1 left, 2 middle, 3 right, 4/5 side.
    public static int buttonSdlToGlfw(int b) {
        return switch (b) { case 1 -> 0; case 2 -> 2; case 3 -> 1; default -> b - 1; };
    }

    public static int buttonGlfwToSdl(int b) {
        return switch (b) { case 0 -> 1; case 1 -> 3; case 2 -> 2; default -> b + 1; };
    }

    // Modifiers: GLFW shift 1, ctrl 2, alt 4, super 8, caps 16, num 32. SDL keymod bits.
    public static int modsSdlToGlfw(int m) {
        int r = 0;
        if ((m & 0x0003) != 0) r |= 1;
        if ((m & 0x00C0) != 0) r |= 2;
        if ((m & 0x0300) != 0) r |= 4;
        if ((m & 0x0C00) != 0) r |= 8;
        if ((m & 0x2000) != 0) r |= 16;
        if ((m & 0x1000) != 0) r |= 32;
        return r;
    }

    public static int modsGlfwToSdl(int m) {
        int r = 0;
        if ((m & 1) != 0) r |= 0x0001;
        if ((m & 2) != 0) r |= 0x0040;
        if ((m & 4) != 0) r |= 0x0100;
        if ((m & 8) != 0) r |= 0x0400;
        if ((m & 16) != 0) r |= 0x2000;
        if ((m & 32) != 0) r |= 0x1000;
        return r;
    }

    /** 26.3 uses -1 for "repeat"; GLFW used 2. */
    public static int actionSdlToGlfw(int a) { return a == -1 ? 2 : a; }
}
