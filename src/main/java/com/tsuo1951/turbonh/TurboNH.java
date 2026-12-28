package com.tsuo1951.turbonh;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = TurboNH.MODID, name = "Turbo-NH", version = "1.0.0", acceptableRemoteVersions = "*")
public class TurboNH {
    public static final String MODID = "turbonh";
    private static final Logger LOGGER = LogManager.getLogger("Turbo-NH");
    private static boolean nativeAvailable;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        nativeAvailable = NativeLoader.load();
        LOGGER.info("Native carregada: {}", nativeAvailable);
    }

    public static boolean isNativeAvailable() {
        return nativeAvailable;
    }
}
