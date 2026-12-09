// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// First-person tweaks rewritten for 26.3, where ItemInHandRenderer became FirstPersonHandsAndItemsRenderer
// and draws from render states: Hands (arm pose), Knife (held-item swap and attack motion),
// Swing Animation (swing style) and Skin Change (your own arm). Same module code as on 26.2.
package net.spectre.client.compat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.spectre.client.module.ModuleRegistry;
import net.spectre.client.module.impl.misc.SkinChangeModule;
import net.spectre.client.module.impl.render.HandsModule;
import net.spectre.client.module.impl.render.KnifeModule;
import net.spectre.client.module.impl.render.SwingAnimationModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class CompatFirstPersonMixin {
    private static HumanoidArm doglover$arm(InteractionHand hand) {
        LocalPlayer player = Minecraft.getInstance().player;
        HumanoidArm main = player != null ? player.getMainArm() : HumanoidArm.RIGHT;
        return hand == InteractionHand.MAIN_HAND ? main : main.getOpposite();
    }

    // Hands: reshape the arm right after the item/arm pose is pushed (26.2: same spot in ItemInHandRenderer)
    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER, ordinal = 0))
    private void doglover$handsPose(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partialTick, float pitch,
                                    InteractionHand hand, float attack, ItemStack stack, float equip, PoseStack pose,
                                    SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (HandsModule.live == null) return;
        boolean main = hand == InteractionHand.MAIN_HAND;
        HandsModule.shape(pose, main, doglover$arm(hand) == HumanoidArm.RIGHT ? 1 : -1);
    }

    // Knife: draw the knife instead of the held sword
    @WrapOperation(method = "submitArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void doglover$knife(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, int outline,
                                Operation<Void> original, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) InteractionHand hand) {
        ItemDisplayContext context = doglover$arm(hand) == HumanoidArm.RIGHT
                ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        if (!KnifeModule.replaceSword(stack, context, pose, collector, light)) original.call(item, pose, collector, light, overlay, outline);
    }

    // Knife: its own attack motion (the attack-progress argument)
    @ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private float doglover$knifeAttackMotion(float attack) {
        return KnifeModule.attackSwing(attack);
    }

    // Swing Animation: replace the vanilla swing with the chosen style
    @WrapOperation(method = "submitArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;swingArm(FLcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/world/entity/HumanoidArm;)V"))
    private void doglover$swingStyle(FirstPersonHandsAndItemsRenderer self, float attack, PoseStack pose, int side, HumanoidArm arm,
                                     Operation<Void> original, @Local(argsOnly = true) InteractionHand hand) {
        SwingAnimationModule style = SwingAnimationModule.active;
        if (style != null && style.covers(hand == InteractionHand.MAIN_HAND)) style.pose(pose, attack, side);
        else original.call(self, attack, pose, side, arm);
    }

    // Skin Change: draw your first-person arm with the chosen skin
    @WrapOperation(method = "renderPlayerHand", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/player/AvatarRenderer;renderRightHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;Z)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/player/AvatarRenderer;renderLeftHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;Z)V")})
    private void doglover$skinChangeArm(AvatarRenderer<?> renderer, PoseStack pose, SubmitNodeCollector collector, int light, Identifier texture,
                                        boolean sleeve, Operation<Void> original) {
        SkinChangeModule module = ModuleRegistry.get(SkinChangeModule.class);
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (module != null && module.isEnabled() && player != null) {
            PlayerSkin own = player.getSkin();
            PlayerSkin skin = module.skinFor(player.getId(), own);
            if (skin != own) {
                texture = skin.body().texturePath();
                Map<?, ?> renderers = ((com.example.client.mixin.AccessorSkinChangeEntityRenderDispatcher) mc.getEntityRenderDispatcher()).spectre$skinChangePlayerRenderers();
                if (renderers.get(skin.model()) instanceof AvatarRenderer<?> swap) renderer = swap;
            }
        }
        original.call(renderer, pose, collector, light, texture, sleeve);
    }
}
