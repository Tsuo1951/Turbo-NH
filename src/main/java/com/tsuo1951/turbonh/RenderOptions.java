package com.tsuo1951.turbonh;

import net.minecraftforge.common.config.Configuration;

public final class RenderOptions {
    public static boolean hintBatching;
    public static boolean fluidIcons;
    public static boolean bioVatCulling;
    public static boolean toolBars;
    public static boolean enclosedTerrainCulling;

    private RenderOptions() {}

    static void load(Configuration config) {
        enclosedTerrainCulling = config.getBoolean("enclosedTerrainCulling", "render", true,
            "Skip fully hidden vanilla terrain cubes before Angelica builds their render passes.");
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
