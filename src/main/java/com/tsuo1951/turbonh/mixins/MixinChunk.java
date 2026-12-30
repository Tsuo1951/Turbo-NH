package com.tsuo1951.turbonh.mixins;

import com.tsuo1951.turbonh.ServerAllocationReducer;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = Chunk.class, priority = 900)
public abstract class MixinChunk {
    @Shadow public World worldObj;

    // Only get/remove lookup keys, never keys used for insertion into chunkTileEntityMap.
    @Redirect(method = "func_150806_e",
        at = @At(value = "NEW", target = "Lnet/minecraft/world/ChunkPosition;", remap = false),
        require = 0)
    private ChunkPosition turbonh$tileLookup(int x, int y, int z) {
        return turbonh$key(x, y, z);
    }

    @Redirect(method = {"getTileEntityUnsafe", "removeInvalidTileEntity"},
        at = @At(value = "NEW", target = "Lnet/minecraft/world/ChunkPosition;", remap = false),
        remap = false, require = 0)
    private ChunkPosition turbonh$forgeTileLookup(int x, int y, int z) {
        return turbonh$key(x, y, z);
    }

    @org.spongepowered.asm.mixin.Unique
    private ChunkPosition turbonh$key(int x, int y, int z) {
        if (!ServerAllocationReducer.tileKeysEnabled || worldObj == null || worldObj.isRemote) {
            return new ChunkPosition(x, y, z);
        }
        return ServerAllocationReducer.tileKey(x, y, z);
    }
}
