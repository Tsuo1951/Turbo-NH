package com.tsuo1951.turbonh;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.RandomAccess;

/** A single static frame. Restore mutable pixels once if a mod reads them after upload. */
final class PackedFrame extends AbstractList<int[][]> implements RandomAccess {
    private int[] palette;
    private byte[] indices;
    private int[] lengths;
    private List<int[][]> restored;

    private PackedFrame(int[] palette, byte[] indices, int[] lengths) {
        this.palette = palette;
        this.indices = indices;
        this.lengths = lengths;
    }

    int payloadSavings() {
        return indices.length * 3 - 4 * (palette.length + lengths.length);
    }

    static final class Encoder {
        // Reuse the palette lookup table across the whole atlas.
        private final int[] slots = new int[512];
        private final int[] colors = new int[256];

        PackedFrame pack(int[][] levels) {
            int count = 0;
            for (int[] level : levels) {
                if (level == null || level.length == 0 || level.length > (1 << 20) - count) return null;
                count += level.length;
            }
            if (count < 64) return null;
            Arrays.fill(slots, -1);
            int used = 0;
            int offset = 0;
            byte[] indices = new byte[count];
            for (int[] level : levels) {
                for (int pixel : level) {
                    int slot = (pixel * 0x9E3779B9) >>> 23;
                    while (slots[slot] >= 0 && colors[slots[slot]] != pixel) {
                        slot = (slot + 1) & 511;
                    }
                    if (slots[slot] < 0) {
                        if (used == colors.length) return null;
                        slots[slot] = used;
                        colors[used++] = pixel;
                    }
                    indices[offset++] = (byte) slots[slot];
                }
            }
            // Leave headroom for array and list headers.
            if (count * 3 - 4 * (used + levels.length) < 128) return null;
            int[] lengths = new int[levels.length];
            for (int i = 0; i < lengths.length; i++) lengths[i] = levels[i].length;
            return new PackedFrame(Arrays.copyOf(colors, used), indices, lengths);
        }
    }

    private List<int[][]> unpack() {
        if (restored == null) {
            int[][] levels = new int[lengths.length][];
            int offset = 0;
            for (int i = 0; i < lengths.length; i++) {
                int[] pixels = levels[i] = new int[lengths[i]];
                for (int j = 0; j < pixels.length; j++) {
                    pixels[j] = palette[indices[offset++] & 255];
                }
            }
            restored = new ArrayList<>(1);
            restored.add(levels);
            discardPacked();
        }
        return restored;
    }

    private void discardPacked() {
        palette = null;
        indices = null;
        lengths = null;
    }

    @Override
    public synchronized int size() {
        return restored == null ? 1 : restored.size();
    }

    @Override
    public synchronized int[][] get(int index) {
        return unpack().get(index);
    }

    @Override
    public synchronized int[][] set(int index, int[][] frame) {
        return unpack().set(index, frame);
    }

    @Override
    public synchronized void add(int index, int[][] frame) {
        unpack().add(index, frame);
        modCount++;
    }

    @Override
    public synchronized int[][] remove(int index) {
        int[][] old = unpack().remove(index);
        modCount++;
        return old;
    }

    @Override
    public synchronized void clear() {
        if (restored == null) {
            discardPacked();
            restored = new ArrayList<>();
        } else {
            restored.clear();
        }
        modCount++;
    }
}
