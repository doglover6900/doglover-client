// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Sends key presses and typed characters to the ImGui GUI before Minecraft sees them. Keys the GUI
// wants are not passed on (the same rule the client used with GLFW on 26.2).
package net.spectre.client.compat.mixin;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.spectre.client.compat.ImGuiImplSdl;
import net.spectre.client.compat.Keys;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KeyboardHandler.class, priority = 500)
public abstract class CompatKeyboardMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void doglover$keyPress(long window, int action, KeyEvent event, CallbackInfo ci) {
        int key = Keys.sdlToGlfw(event.key());
        if (!ImGuiImplSdl.onKey(key, event.key(), Keys.actionSdlToGlfw(action), Keys.modsSdlToGlfw(event.modifiers()))) ci.cancel();
    }

    @Inject(method = "charTyped", at = @At("HEAD"))
    private void doglover$charTyped(long window, CharacterEvent event, CallbackInfo ci) {
        ImGuiImplSdl.onChar(event.codepoint());
    }
}
