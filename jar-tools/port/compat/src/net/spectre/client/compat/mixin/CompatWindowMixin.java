// Frost Client 26.3 port (GPL-3.0-only, like Spectre).
// Puts the snowflake window icon back. On 26.2 WindowIcon set it through GLFW; 26.3 uses SDL, so this hands
// the same snowflake images to Minecraft's own icon code right after it sets the default icon.
package net.spectre.client.compat.mixin;

import com.mojang.blaze3d.platform.IconSet;
import com.mojang.blaze3d.platform.Window;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public abstract class CompatWindowMixin {
    private static final int[] FROST_ICON_SIZES = {16, 32, 48, 64, 128, 256};

    @Shadow
    private void setIcon(List<IoSupplier<InputStream>> icons) throws java.io.IOException {}

    @Inject(method = "setIcon(Lnet/minecraft/server/packs/PackMetadataResources;Lcom/mojang/blaze3d/platform/IconSet;)V", at = @At("TAIL"))
    private void frost$snowIcon(PackMetadataResources resources, IconSet iconSet, CallbackInfo ci) {
        List<IoSupplier<InputStream>> icons = new ArrayList<>();
        for (int size : FROST_ICON_SIZES) {
            String path = "/assets/spectre/icons/icon_" + size + ".png";
            if (CompatWindowMixin.class.getResource(path) != null)
                icons.add(() -> CompatWindowMixin.class.getResourceAsStream(path));
        }
        if (icons.isEmpty()) return;
        try {
            setIcon(icons);
        } catch (Throwable t) {
            org.slf4j.LoggerFactory.getLogger("Frost Client").warn("Could not set the snowflake window icon", t);
        }
    }
}
