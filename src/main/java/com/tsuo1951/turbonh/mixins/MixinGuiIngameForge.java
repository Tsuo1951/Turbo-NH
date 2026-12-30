package com.tsuo1951.turbonh.mixins;

import com.tsuo1951.turbonh.RenderScratchReuse;
import net.minecraftforge.client.GuiIngameForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = GuiIngameForge.class, priority = 900, remap = false)
public abstract class MixinGuiIngameForge {
    @Redirect(method = "renderHUDText(II)V",
        at = @At(value = "INVOKE", target = "Ljava/lang/String;format(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;"),
        require = 0, remap = false)
    private String turbonh$format(String pattern, Object[] args) {
        return RenderScratchReuse.format(pattern, args);
    }
}
