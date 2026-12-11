package net.spectre.client.mixin.frost;

import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.spectre.client.module.impl.render.FrostWardrobeModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Frost Wardrobe: swaps the item model of your own pickaxe/axe/shovel/hoe for the chosen skin. */
@Mixin(ItemModelResolver.class)
public abstract class FrostToolSkinMixin {
    @Unique private static ItemStack frost$stack;
    @Unique private static ItemOwner frost$owner;

    @Inject(method = "appendItemLayers", at = @At("HEAD"))
    private void frost$remember(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context, Level level, ItemOwner owner, int seed, CallbackInfo ci) {
        frost$stack = stack;
        frost$owner = owner;
    }

    @ModifyArg(method = "appendItemLayers", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemModelResolver;getItemModel(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/item/ItemModel;"))
    private Identifier frost$skin(Identifier id) {
        Identifier out = FrostWardrobeModule.itemModel(id, frost$stack, frost$owner);
        frost$stack = null;
        frost$owner = null;
        return out;
    }
}
