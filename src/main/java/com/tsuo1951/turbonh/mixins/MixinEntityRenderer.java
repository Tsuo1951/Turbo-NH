package com.tsuo1951.turbonh.mixins;

import com.tsuo1951.turbonh.RenderScratchReuse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = EntityRenderer.class, priority = 900, remap = false)
public abstract class MixinEntityRenderer {
    // MCP and runtime SRG names. Leave other renderers' replacements alone.
    @Redirect(method = {"updateCameraAndRender(F)V", "func_78480_b(F)V"},
        at = @At(value = "NEW", target = "net/minecraft/client/gui/ScaledResolution"),
        require = 0, remap = false)
    private ScaledResolution turbonh$resolution(Minecraft mc, int width, int height) {
        return RenderScratchReuse.resolution(mc, width, height);
    }
}
