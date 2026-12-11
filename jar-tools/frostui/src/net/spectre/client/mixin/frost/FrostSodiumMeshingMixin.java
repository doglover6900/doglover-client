// Frost Client (new file, not part of Spectre): Xray with Sodium.
// Spectre's Xray swaps hidden blocks out while vanilla builds a chunk mesh (MixinSectionCompiler), but Sodium builds
// chunk meshes itself, so Spectre turned Xray off when Sodium was installed. This does the same swap inside Sodium's
// chunk builder: every block that Xray would hide (or fade) is read as air, so Sodium neither draws it nor counts it
// as a wall. Only used when Sodium is installed (frost.sodium.mixins.json, @Pseudo, required: false).
package net.spectre.client.mixin.frost;

import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.spectre.client.module.impl.render.XrayModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask", remap = false)
public abstract class FrostSodiumMeshingMixin {
    @Unique
    private static final ThreadLocal<BlockPos.MutableBlockPos> FROST$POS = ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    @Redirect(method = "execute", remap = false, require = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/caffeinemc/mods/sodium/client/world/LevelSlice;getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState frost$xrayBlockState(LevelSlice slice, int x, int y, int z) {
        BlockState state = slice.getBlockState(x, y, z);
        XrayModule.Snapshot xray = XrayModule.active;
        if (xray == null || state.isAir()) return state;
        // Sodium has no see-through pass for these, so anything not fully shown is hidden.
        return xray.alphaFor(slice, state, FROST$POS.get().set(x, y, z)) >= 1.0F ? state : Blocks.AIR.defaultBlockState();
    }
}
