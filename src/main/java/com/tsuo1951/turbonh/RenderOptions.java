package com.tsuo1951.turbonh;

import net.minecraftforge.common.config.Configuration;

public final class RenderOptions {
    public static boolean hintBatching;
    public static boolean fluidIcons;
    public static boolean bioVatCulling;
    public static boolean toolBars;

    private RenderOptions() {}

    static void load(Configuration config) {
        hintBatching = config.getBoolean("hintBatching", "render", true,
            "Batch visible StructureLib hints while respecting depth changes.");
        fluidIcons = config.getBoolean("fluidIcons", "render", true,
            "Resolve GregTech fluid display icons without temporary streams.");
        bioVatCulling = config.getBoolean("bioVatCulling", "render", true,
            "Skip fully enclosed BartWorks Bio Vat fluid before looking up its color.");
        toolBars = config.getBoolean("toolBars", "render", true,
            "Draw compatible GregTech durability and charge icons in one batch.");
    }
}
