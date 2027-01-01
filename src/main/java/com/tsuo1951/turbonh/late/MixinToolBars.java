package com.tsuo1951.turbonh.late;

import com.tsuo1951.turbonh.RenderOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import gregtech.GTMod;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.common.render.MetaGeneratedToolRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "gregtech.common.render.MetaGeneratedToolRenderer", remap = false)
public abstract class MixinToolBars {
    @Shadow(remap = false)
    private void renderIcon(IIconContainer icon) {
        throw new AssertionError();
    }

    @Unique private IIconContainer turbonh$durability;

    // In GT5U the charge branch always calls renderIcon, including for a null charge icon.
    // Require both call sites so a changed renderer cannot silently lose a durability bar.
    @Redirect(method = "renderItem", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lgregtech/common/render/MetaGeneratedToolRenderer;renderIcon(Lgregtech/api/interfaces/IIconContainer;)V"),
        remap = false, require = 1)
    private void turbonh$firstBar(MetaGeneratedToolRenderer owner, IIconContainer icon) {
        if (RenderOptions.toolBars && GTMod.proxy.mRenderItemChargeBar) {
            turbonh$durability = icon;
        } else {
            renderIcon(icon);
        }
    }

    @Redirect(method = "renderItem", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lgregtech/common/render/MetaGeneratedToolRenderer;renderIcon(Lgregtech/api/interfaces/IIconContainer;)V"),
        remap = false, require = 1)
    private void turbonh$secondBar(MetaGeneratedToolRenderer owner, IIconContainer charge) {
        IIconContainer durability = turbonh$durability;
        turbonh$durability = null;
        if (durability == null) {
            renderIcon(charge);
            return;
        }
        if (charge == null || !TextureMap.locationItemsTexture.equals(durability.getTextureFile())
            || !TextureMap.locationItemsTexture.equals(charge.getTextureFile())) {
            renderIcon(durability);
            renderIcon(charge);
            return;
        }

        IIcon first = durability.getIcon();
        IIcon firstOverlay = durability.getOverlayIcon();
        IIcon second = charge.getIcon();
        IIcon secondOverlay = charge.getOverlayIcon();
        if (first == null || second == null) {
            renderIcon(durability);
            renderIcon(charge);
            return;
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationItemsTexture);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        Tessellator out = Tessellator.instance;
        out.startDrawingQuads();
        out.setNormal(0, 0, -1);
        turbonh$quad(out, first);
        if (firstOverlay != null && firstOverlay != Textures.InvisibleIcon.INVISIBLE_ICON) {
            turbonh$quad(out, firstOverlay);
        }
        turbonh$quad(out, second);
        if (secondOverlay != null && secondOverlay != Textures.InvisibleIcon.INVISIBLE_ICON) {
            turbonh$quad(out, secondOverlay);
        }
        out.draw();
    }

    @Unique
    private static void turbonh$quad(Tessellator out, IIcon icon) {
        float left = icon.getMinU(), right = icon.getMaxU();
        float top = icon.getMinV(), bottom = icon.getMaxV();
        out.addVertexWithUV(0, 16, 0.001, left, bottom);
        out.addVertexWithUV(16, 16, 0.001, right, bottom);
        out.addVertexWithUV(16, 0, 0.001, right, top);
        out.addVertexWithUV(0, 0, 0.001, left, top);
    }
}
