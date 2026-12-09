// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Borderless fullscreen (No Inv Leak's option), rewritten for 26.3. 26.2 swapped GLFW's exclusive fullscreen
// for a borderless window by hand. 26.3 (SDL) already has both modes and picks one with its
// exclusiveFullscreen flag, so while borderless is wanted this makes that flag read false.
// BorderlessFullscreen.tick (unchanged client code) switches over through Switchable when the setting changes.
package net.spectre.client.compat.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.WindowEventHandler;
import net.spectre.client.gui.BorderlessFullscreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public abstract class CompatBorderlessWindowMixin implements BorderlessFullscreen.Switchable, net.spectre.client.compat.FullscreenState {
    @Shadow private boolean fullscreen;
    @Shadow private boolean fullscreenRequested;
    @Shadow private boolean exclusiveFullscreen;
    @Shadow @Final private WindowEventHandler eventHandler;
    @Shadow private void setMode() {}

    @Unique private boolean doglover$borderless;

    @ModifyExpressionValue(method = {"applyFullscreenMode", "useBorderlessFullscreenWindow"},
            at = @At(value = "FIELD", target = "Lcom/mojang/blaze3d/platform/Window;exclusiveFullscreen:Z"))
    private boolean doglover$preferBorderless(boolean exclusive) {
        return exclusive && !BorderlessFullscreen.wanted();
    }

    // remembers whether borderless was wanted when the mode was last applied, so tick() only switches on a change
    @Inject(method = "setMode", at = @At("TAIL"))
    private void doglover$rememberMode(CallbackInfo ci) {
        doglover$borderless = BorderlessFullscreen.wanted();
    }

    @Override
    public boolean doglover$isFullscreen() {
        return fullscreen;
    }

    @Override
    public boolean spectre$isBorderless() {
        return doglover$borderless;
    }

    @Override
    public void spectre$reapplyMode() {
        if (!fullscreenRequested) return;
        setMode();
        eventHandler.framebufferSizeChanged();
    }
}
