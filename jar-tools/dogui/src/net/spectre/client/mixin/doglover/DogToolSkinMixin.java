package net.spectre.client.mixin.doglover;

import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.spectre.client.module.impl.render.DogWardrobeModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Doglover Dog Wardrobe: swaps the item model of your own pickaxe/axe/shovel/hoe for the chosen skin. */
@Mixin(ItemModelResolver.class)
public abstract class DogToolSkinMixin {
    @Unique private static ItemStack dog$stack;
    @Unique private static ItemOwner dog$owner;

    @Inject(method = "appendItemLayers", at = @At("HEAD"))
    private void dog$remember(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context, Level level, ItemOwner owner, int seed, CallbackInfo ci) {
        dog$stack = stack;
        dog$owner = owner;
    }

    @ModifyArg(method = "appendItemLayers", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemModelResolver;getItemModel(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/item/ItemModel;"))
    private Identifier dog$skin(Identifier id) {
        Identifier out = DogWardrobeModule.itemModel(id, dog$stack, dog$owner);
        dog$stack = null;
        dog$owner = null;
        return out;
    }
}
