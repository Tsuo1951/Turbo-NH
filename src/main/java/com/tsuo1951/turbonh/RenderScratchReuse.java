package com.tsuo1951.turbonh;

import java.util.Arrays;
import java.util.Formatter;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

public final class RenderScratchReuse {
    public static volatile boolean enabled;
    private static final ThreadLocal<RenderScratchReuse> LOCAL = ThreadLocal.withInitial(RenderScratchReuse::new);

    private ScaledResolution scaled;
    private int width, height, scale;
    private boolean unicode;
    private final StringBuilder buffer = new StringBuilder(96);
    private final Formatter formatter = new Formatter(buffer, Locale.ROOT);
    private final Line[] lines = new Line[8];
    private int next;

    public static ScaledResolution resolution(Minecraft mc, int w, int h) {
        if (!enabled) return new ScaledResolution(mc, w, h);
        RenderScratchReuse s = LOCAL.get();
        int scale = mc.gameSettings.guiScale;
        boolean unicode = mc.func_152349_b();
        if (s.scaled == null || s.width != w || s.height != h || s.scale != scale || s.unicode != unicode) {
            s.scaled = new ScaledResolution(mc, w, h);
            s.width = w;
            s.height = h;
            s.scale = scale;
            s.unicode = unicode;
        }
        return s.scaled;
    }

    public static String format(String pattern, Object[] args) {
        if (!enabled || pattern == null || pattern.length() > 128 || args == null || args.length > 8) {
            return String.format(pattern, args);
        }
        // Only retain immutable HUD values. Never cache a mod's Formattable or an event list.
        for (Object value : args) {
            if (value instanceof String && ((String) value).length() <= 256) continue;
            if (!(value instanceof Integer || value instanceof Double || value instanceof Float
                || value instanceof Boolean)) return String.format(pattern, args);
        }
        return LOCAL.get().line(pattern, args, Locale.getDefault(Locale.Category.FORMAT));
    }

    private String line(String pattern, Object[] args, Locale locale) {
        Line line = null;
        for (Line candidate : lines) {
            if (candidate != null && pattern.equals(candidate.pattern)) {
                line = candidate;
                break;
            }
        }
        if (line == null) {
            line = new Line(pattern, args.length);
            lines[next] = line;
            next = (next + 1) % lines.length;
        }
        if (locale.equals(line.locale) && Arrays.equals(args, line.values)) return line.text;
        buffer.setLength(0);
        formatter.format(locale, pattern, args);
        String text = buffer.toString();
        if (buffer.capacity() > 2048) {
            buffer.setLength(0);
            buffer.trimToSize();
        }
        if (text.length() <= 512 && args.length == line.values.length) {
            System.arraycopy(args, 0, line.values, 0, args.length);
            line.locale = locale;
            line.text = text;
        }
        return text;
    }

    private static final class Line {
        final String pattern;
        final Object[] values;
        Locale locale;
        String text;

        Line(String pattern, int size) {
            this.pattern = pattern;
            values = new Object[size];
        }
    }
}
