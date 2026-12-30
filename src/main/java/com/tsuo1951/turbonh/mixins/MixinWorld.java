package com.tsuo1951.turbonh.mixins;

import com.tsuo1951.turbonh.ServerAllocationReducer;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// Loaded on physical clients only. The integrated server shares this World class.
@Mixin(value = World.class, priority = 900)
public abstract class MixinWorld {
    @Redirect(method = "updateEntityWithOptionalForce",
        at = @At(value = "NEW", target = "Lnet/minecraft/world/ChunkCoordIntPair;", ordinal = 0, remap = false),
        require = 0)
    private ChunkCoordIntPair turbonh$forcedChunkKey(int x, int z) {
        if (!ServerAllocationReducer.enabled || ((World) (Object) this).isRemote) {
            return new ChunkCoordIntPair(x, z);
        }
        return ServerAllocationReducer.key(x, z);
    }
}
