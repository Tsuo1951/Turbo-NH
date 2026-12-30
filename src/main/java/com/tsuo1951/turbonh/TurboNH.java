package com.tsuo1951.turbonh;

import cpw.mods.fml.common.Mod;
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
        if (!Boolean.getBoolean("turbonh.disableTexturePixelRelease")) {
            MinecraftForge.EVENT_BUS.register(new TexturePixelRelease());
        }
    }
}
