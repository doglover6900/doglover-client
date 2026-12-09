// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// 26.3 removed Window.isFullscreen(); the 26.3 build points that call here. CompatBorderlessWindowMixin
// adds the interface to the window.
package net.spectre.client.compat;

import com.mojang.blaze3d.platform.Window;

public interface FullscreenState {
    boolean doglover$isFullscreen();
}
