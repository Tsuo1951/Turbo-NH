package com.tsuo1951.turbonh;

import java.util.Arrays;
import java.util.Random;

/** Standalone Java 8 regression check. Run with assertions enabled (-ea). */
public final class PackedFrameCheck {
    public static void main(String[] args) {
        PackedFrame.Encoder encoder = new PackedFrame.Encoder();
        Random random = new Random(1951);
        int[] colors = new int[256];
        for (int i = 0; i < colors.length; i++) colors[i] = random.nextInt();
        colors[0] = 0x00123456;
        for (int n = 1; n <= 256; n++) {
            int[][] frame = { new int[1024], new int[256], new int[64], new int[1] };
            for (int[] level : frame) {
                for (int i = 0; i < level.length; i++) level[i] = colors[i % n];
            }
            PackedFrame packed = encoder.pack(frame);
            assert packed != null && packed.size() == 1 && packed.payloadSavings() > 0;
            encoder.pack(new int[1][256]); // scratch space must not alias earlier palettes
            assert Arrays.deepEquals(frame, packed.get(0));
            packed.get(0)[0][0] = 42;
            assert packed.get(0)[0][0] == 42;
            assert packed.remove(0)[0][0] == 42 && packed.isEmpty();
        }
        PackedFrame reload = encoder.pack(new int[1][256]);
        reload.clear();
        assert reload.isEmpty();
        int[][] replacement = new int[1][16];
        reload.add(replacement);
        assert reload.get(0) == replacement;
        int[][] gradient = new int[1][1024];
        for (int i = 0; i < 257; i++) gradient[0][i] = i;
        assert encoder.pack(gradient) == null;
        assert encoder.pack(new int[][] { new int[256], null }) == null;
        assert encoder.pack(new int[1][16]) == null;
        System.out.println("PackedFrame checks passed");
    }
}
