package com.tsuo1951.turbonh.late;

import com.tsuo1951.turbonh.RenderOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import bartworks.common.blocks.BlockBioFluid;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "bartworks.client.renderer.RendererSwitchingColorFluid", remap = false)
public abstract class MixinBioVatFluid {
    @Inject(method = "renderWorldBlock", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void turbonh$skipInterior(IBlockAccess view, int x, int y, int z, Block block, int model,
        RenderBlocks renderer, CallbackInfoReturnable<Boolean> result) {
        if (!RenderOptions.bioVatCulling || renderer.renderAllFaces || block == null
            || block.getClass() != BlockBioFluid.class) return;

        // Exact BlockBioFluid inherits Forge's same-block face rejection.
        // Keep all boundary geometry, flowing UVs and lighting in the original renderer.
        if (view.getBlock(x, y + 1, z) == block && view.getBlock(x, y - 1, z) == block
            && view.getBlock(x - 1, y, z) == block && view.getBlock(x + 1, y, z) == block
            && view.getBlock(x, y, z - 1) == block && view.getBlock(x, y, z + 1) == block) {
            result.setReturnValue(false);
        }
    }
}
