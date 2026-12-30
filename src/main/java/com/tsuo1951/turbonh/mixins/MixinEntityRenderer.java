package com.tsuo1951.turbonh.mixins;

import com.tsuo1951.turbonh.RenderScratchReuse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = EntityRenderer.class, priority = 900)
public abstract class MixinEntityRenderer {
    @Redirect(method = "updateCameraAndRender",
        at = @At(value = "NEW", target = "Lnet/minecraft/client/gui/ScaledResolution;", remap = false),
        require = 0)
    private ScaledResolution turbonh$resolution(Minecraft mc, int width, int height) {
        return RenderScratchReuse.resolution(mc, width, height);
    }
}
