package com.tsuo1951.turbonh.late;

import com.tsuo1951.turbonh.RenderOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Pseudo
@Mixin(targets = "com.gtnewhorizon.structurelib.ClientProxy$ForgeEventHandler", remap = false)
public abstract class MixinStructureHints {
    @Unique private int turbonh$visibleHints;

    @Inject(method = "onRenderWorldLast", at = @At("HEAD"), require = 0, remap = false)
    private void turbonh$resetBatch(CallbackInfo ci) {
        turbonh$visibleHints = 0;
    }

    // StructureLib 1.4.47 compares cubeDrawn + 1 against 4096 / 36 after
    // frustum rejection. Its size flush never resets cubeDrawn. Only change
    // that threshold, leaving depth transitions and the final draw intact.
    @ModifyConstant(method = "onRenderWorldLast", constant = @Constant(intValue = 113),
        require = 0, allow = 1, remap = false)
    private int turbonh$batchLimit(int original) {
        if (!RenderOptions.hintBatching) return original;
        // Count only visible cubes. A partial batch carried across an existing
        // flush can only shorten the next batch. Each cube emits at most 36 vertices.
        if (++turbonh$visibleHints >= original) {
            turbonh$visibleHints = 1;
            return 0;
        }
        return Integer.MAX_VALUE;
    }
}
