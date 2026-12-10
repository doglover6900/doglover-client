package net.spectre.client.mixin.doglover;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.spectre.client.module.impl.render.DogWardrobeModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Doglover Dog Wardrobe: puts the chosen cape on your own player (and on your elytra). Runs after Spectre's skin changer. */
@Mixin(value = AvatarRenderer.class, priority = 1500)
public abstract class DogCapeMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void dog$cape(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        state.skin = DogWardrobeModule.capeSkin(avatar, state.skin);
    }
}
