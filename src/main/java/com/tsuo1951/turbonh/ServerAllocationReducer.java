package com.tsuo1951.turbonh;

import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.ChunkPosition;

/** Query keys only. The maps are always queried and no world or tile entity is retained. */
public final class ServerAllocationReducer {
    public static volatile boolean enabled;
    public static volatile boolean tileKeysEnabled;

    private static final int SETS = 1024;
    private static final int WAYS = 4;
    private static final ThreadLocal<Cache> CACHE = ThreadLocal.withInitial(Cache::new);
    private static volatile Stats stats;

    static final class Stats {
        final long threadId;
        volatile long lookups, hits, tileLookups, tileHits;

        Stats(long threadId) {
            this.threadId = threadId;
        }
    }

    private static final class Cache {
        final ChunkCoordIntPair[] chunks = new ChunkCoordIntPair[SETS * WAYS];
        final byte[] chunkVictim = new byte[SETS];
        ChunkCoordIntPair lastChunk;
        ChunkPosition[] tiles;
        byte[] tileVictim;
        ChunkPosition lastTile;
    }

    static Stats begin(long threadId) {
        return stats = new Stats(threadId);
    }

    static void end() {
        stats = null;
    }

    private ServerAllocationReducer() {}

    private static int mix(int hash) {
        hash ^= hash >>> 16;
        hash *= 0x7feb352d;
        hash ^= hash >>> 15;
        hash *= 0x846ca68b;
        return hash ^ (hash >>> 16);
    }

    private static boolean matches(ChunkCoordIntPair key, int x, int z) {
        return key != null && key.chunkXPos == x && key.chunkZPos == z;
    }

    private static boolean matches(ChunkPosition key, int x, int y, int z) {
        return key != null && key.chunkPosX == x && key.chunkPosY == y && key.chunkPosZ == z;
    }

    private static void count(boolean tile, boolean hit) {
        Stats current = stats;
        if (current == null || current.threadId != Thread.currentThread().getId()) return;
        if (tile) {
            current.tileLookups++;
            if (hit) current.tileHits++;
        } else {
            current.lookups++;
            if (hit) current.hits++;
        }
    }

    public static ChunkCoordIntPair key(int x, int z) {
        Cache cache = CACHE.get();
        ChunkCoordIntPair last = cache.lastChunk;
        if (matches(last, x, z)) {
            count(false, true);
            return last;
        }

        int set = mix(x * 0x9e3779b9 ^ z * 0x85ebca6b) & (SETS - 1);
        int base = set * WAYS;
        int free = -1;
        for (int i = base; i < base + WAYS; i++) {
            ChunkCoordIntPair key = cache.chunks[i];
            if (matches(key, x, z)) {
                count(false, true);
                return cache.lastChunk = key;
            }
            if (key == null && free == -1) free = i;
        }

        int slot = free;
        if (slot == -1) {
            slot = base + (cache.chunkVictim[set]++ & (WAYS - 1));
        }
        count(false, false);
        // Keys are never mutated, including when Hodgepodge makes their fields mutable.
        return cache.lastChunk = cache.chunks[slot] = new ChunkCoordIntPair(x, z);
    }

    public static ChunkPosition tileKey(int x, int y, int z) {
        Cache cache = CACHE.get();
        ChunkPosition last = cache.lastTile;
        if (matches(last, x, y, z)) {
            count(true, true);
            return last;
        }
        if (cache.tiles == null) {
            cache.tiles = new ChunkPosition[SETS * WAYS];
            cache.tileVictim = new byte[SETS];
        }
        int set = mix(x * 0x9e3779b9 ^ y * 0x85ebca6b ^ z * 0xc2b2ae35) & (SETS - 1);
        int base = set * WAYS;
        int free = -1;
        for (int i = base; i < base + WAYS; i++) {
            ChunkPosition key = cache.tiles[i];
            if (matches(key, x, y, z)) {
                count(true, true);
                return cache.lastTile = key;
            }
            if (key == null && free == -1) free = i;
        }
        int slot = free;
        if (slot == -1) {
            slot = base + (cache.tileVictim[set]++ & (WAYS - 1));
        }
        count(true, false);
        return cache.lastTile = cache.tiles[slot] = new ChunkPosition(x, y, z);
    }
}
