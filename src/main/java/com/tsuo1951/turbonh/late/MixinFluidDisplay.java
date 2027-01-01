package com.tsuo1951.turbonh.late;

import com.tsuo1951.turbonh.RenderOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import net.minecraft.util.IIcon;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "gregtech.common.items.ItemFluidDisplay", remap = false)
public abstract class MixinFluidDisplay {
    @Inject(method = {"getIconFromDamage(I)Lnet/minecraft/util/IIcon;", "func_77617_a(I)Lnet/minecraft/util/IIcon;"},
        at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void turbonh$stillIcon(int meta, CallbackInfoReturnable<IIcon> result) {
        if (!RenderOptions.fluidIcons) return;
        Fluid fluid = FluidRegistry.getFluid(meta);
        IIcon icon = fluid == null ? null : fluid.getStillIcon();
        if (icon == null && FluidRegistry.WATER != null) icon = FluidRegistry.WATER.getStillIcon();
        if (icon == null) throw new IllegalStateException();
        result.setReturnValue(icon);
    }
}
