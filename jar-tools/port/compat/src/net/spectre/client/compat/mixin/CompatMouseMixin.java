// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Feeds mouse movement, clicks and scrolling to the ImGui GUI. Minecraft still gets every event,
// as it did with GLFW on 26.2 (the GUI is a Minecraft screen, so clicks land there anyway).
package net.spectre.client.compat.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.spectre.client.compat.ImGuiImplSdl;
import net.spectre.client.compat.Keys;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MouseHandler.class, priority = 500)
public abstract class CompatMouseMixin {
    @Shadow public abstract double xpos();
    @Shadow public abstract double ypos();

    @Inject(method = "onButton", at = @At("HEAD"))
    private void doglover$onButton(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        ImGuiImplSdl.onMouseButton(Keys.buttonSdlToGlfw(info.button()), action, Keys.modsSdlToGlfw(info.modifiers()));
    }

    @Inject(method = "onScroll", at = @At("HEAD"))
    private void doglover$onScroll(long window, double x, double y, CallbackInfo ci) {
        ImGuiImplSdl.onScroll(x, y);
    }

    @Inject(method = "onMove", at = @At("RETURN"))
    private void doglover$onMove(long window, double x, double y, double dx, double dy, CallbackInfo ci) {
        ImGuiImplSdl.onCursor(xpos(), ypos());
    }
}
