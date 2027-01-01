package com.tsuo1951.turbonh;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;
import cpw.mods.fml.relauncher.FMLLaunchHandler;

@LateMixin
public final class TurboLateMixins implements ILateMixinLoader {
    @Override
    public String getMixinConfig() {
        return "mixins.turbonh.late.json";
    }

    @Override
    public List<String> getMixins(Set<String> mods) {
        List<String> mixins = new ArrayList<>(4);
        if (!FMLLaunchHandler.side().isClient()) return mixins;
        if (mods.contains("structurelib")) mixins.add("MixinStructureHints");
        if (mods.contains("gregtech")) {
            mixins.add("MixinFluidDisplay");
            mixins.add("MixinToolBars");
            if (mods.contains("bartworks")) mixins.add("MixinBioVatFluid");
        }
        return mixins;
    }
}
