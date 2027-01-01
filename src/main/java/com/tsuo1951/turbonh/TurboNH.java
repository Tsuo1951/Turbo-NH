package com.tsuo1951.turbonh;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.config.Configuration;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraftforge.common.MinecraftForge;

@Mod(modid = TurboNH.MODID, name = "Turbo-NH", version = "1.0.0", acceptableRemoteVersions = "*")
public class TurboNH {
    public static final String MODID = "turbonh";

    @SideOnly(Side.CLIENT)
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Configuration config = new Configuration(event.getSuggestedConfigurationFile());
        config.load();
        boolean debug = config.getBoolean("debugLogs", "general", false,
            "Print texture optimization statistics after atlas upload.");
        RenderScratchReuse.enabled = config.getBoolean("renderScratchReuse", "general", true,
            "Reuse camera GUI scale calculations and classic F3 formatting buffers.");
        ServerAllocationReducer.enabled = config.getBoolean("serverAllocationReducer", "general", true,
            "Reuse chunk lookup keys during integrated server entity updates.");
        ServerAllocationReducer.tileKeysEnabled = config.getBoolean("tileEntityKeyReuse", "general", true,
            "Reuse coordinate keys for integrated server tile entity lookups.");
        RenderOptions.load(config);
        if (config.hasChanged()) config.save();

        AllocationProfiler profiler = new AllocationProfiler();
        ClientCommandHandler.instance.registerCommand(profiler);
        FMLCommonHandler.instance().bus().register(profiler);
        if (!Boolean.getBoolean("turbonh.disableTexturePixelRelease")) {
            MinecraftForge.EVENT_BUS.register(new TexturePixelRelease(debug));
        }
    }
}
