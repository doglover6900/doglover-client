package net.spectre.client.mixin.frost;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.spectre.client.module.impl.render.FrostWardrobeModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Frost Wardrobe: puts the chosen cape on your own player (and on your elytra). Runs after Spectre's skin changer. */
@Mixin(value = AvatarRenderer.class, priority = 1500)
public abstract class FrostCapeMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void frost$cape(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        state.skin = FrostWardrobeModule.capeSkin(avatar, state.skin);
    }
}
