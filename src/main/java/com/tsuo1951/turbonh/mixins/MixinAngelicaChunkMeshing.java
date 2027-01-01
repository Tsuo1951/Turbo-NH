package com.tsuo1951.turbonh.mixins;

import com.llamalad7.mixinextras.sugar.Local;
import com.tsuo1951.turbonh.RenderOptions;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.init.Blocks;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.rendering.celeritas.AngelicaChunkBuilderMeshingTask", remap = false)
public abstract class MixinAngelicaChunkMeshing {
    // Only skip this block's geometry. The caller still handles logged fluids and section visibility.
    @Inject(method = "renderBlockPasses", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void turbonh$skipEnclosedTerrain(CallbackInfo ci,
        @Local(argsOnly = true) Block block,
        // The first int is metadata, followed by world coordinates.
        @Local(argsOnly = true, ordinal = 1) int x,
        @Local(argsOnly = true, ordinal = 2) int y,
        @Local(argsOnly = true, ordinal = 3) int z,
        @Local(argsOnly = true) boolean canRenderOffThread,
        @Local(argsOnly = true) RenderBlocks renderer) {
        if (!RenderOptions.enclosedTerrainCulling || !canRenderOffThread) return;
        if (block != Blocks.stone && block != Blocks.dirt && block != Blocks.gravel
            && block != Blocks.sand && block != Blocks.netherrack && block != Blocks.end_stone
            && block != Blocks.bedrock && block != Blocks.cobblestone) return;
        if (renderer.renderAllFaces || renderer.hasOverrideBlockTexture() || block.getRenderType() != 0) return;

        // Test the top first so exposed surfaces return early. Respect Angelica's face rules.
        IBlockAccess world = renderer.blockAccess;
        if (block.shouldSideBeRendered(world, x, y + 1, z, 1)
            || block.shouldSideBeRendered(world, x, y - 1, z, 0)
            || block.shouldSideBeRendered(world, x - 1, y, z, 4)
            || block.shouldSideBeRendered(world, x + 1, y, z, 5)
            || block.shouldSideBeRendered(world, x, y, z - 1, 2)
            || block.shouldSideBeRendered(world, x, y, z + 1, 3)) return;

        ci.cancel();
    }
}
