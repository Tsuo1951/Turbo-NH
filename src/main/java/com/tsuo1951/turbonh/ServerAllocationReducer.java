package com.tsuo1951.turbonh;

import net.minecraft.world.ChunkCoordIntPair;

/** Bounded per-thread lookup keys. No world, entity, ticket or lookup result is retained. */
public final class ServerAllocationReducer {
    public static volatile boolean enabled;
    private static final ThreadLocal<ChunkCoordIntPair[]> KEYS =
        ThreadLocal.withInitial(() -> new ChunkCoordIntPair[256]);

    private static volatile Stats stats;

    static final class Stats {
        final long threadId;
        volatile long lookups;
        volatile long hits;

        Stats(long threadId) {
            this.threadId = threadId;
        }
    }

    static Stats begin(long threadId) {
        return stats = new Stats(threadId);
    }

    static void end() {
        stats = null;
    }

    private ServerAllocationReducer() {}

    public static ChunkCoordIntPair key(int x, int z) {
        ChunkCoordIntPair[] keys = KEYS.get();
        int slot = (x * 31 + z) & 255;
        ChunkCoordIntPair key = keys[slot];
        boolean hit = key != null && key.chunkXPos == x && key.chunkZPos == z;
        Stats current = stats;
        if (current != null && current.threadId == Thread.currentThread().getId()) {
            current.lookups++;
            if (hit) current.hits++;
        }
        if (!hit) {
            // Replace on collisions. Never mutate a pair, even with mutable-coordinate mixins.
            key = new ChunkCoordIntPair(x, z);
            keys[slot] = key;
        }
        return key;
    }
}
