package com.tsuo1951.turbonh;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class NativeLoader {
    private NativeLoader() {
    }

    public static boolean load() {
        if (!"aarch64".equals(System.getProperty("os.arch"))) {
            return false;
        }
        try (InputStream in = NativeLoader.class.getResourceAsStream("/natives/android-aarch64/libturbonh.so")) {
            if (in == null) {
                return false;
            }
            Path file = Files.createTempFile("libturbonh", ".so");
            file.toFile().deleteOnExit();
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            System.load(file.toAbsolutePath().toString());
            return ping() == 42;
        } catch (Exception | UnsatisfiedLinkError e) {
            e.printStackTrace();
            return false;
        }
    }

    private static native int ping();
}
