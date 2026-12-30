package com.tsuo1951.turbonh;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.config.Configuration;
import cpw.mods.fml.common.Loader;
import java.io.File;

public final class TexturePixelRelease {
    private static final Logger LOG = LogManager.getLogger("Turbo-NH");
    private boolean disabled;
    private final boolean debugLogs;

    public TexturePixelRelease() {
        Configuration config = new Configuration(new File(Loader.instance().getConfigDir(), "turbonh.cfg"));
        config.load();
        debugLogs = config.getBoolean("debugLogs", "general", false,
            "Print texture optimization statistics after atlas upload.");
        if (config.hasChanged()) config.save();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void afterUpload(TextureStitchEvent.Post event) {
        if (disabled) return;
        try {
            compact(event.map);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            disabled = true;
            LOG.warn("TexturePixelRelease disabled for this session after atlas incompatibility", ex);
        }
    }

    private void compact(TextureMap atlas) throws IllegalAccessException {
        Field uploaded = ReflectionHelper.findField(TextureMap.class, "mapUploadedSprites", "field_94252_e");
        Field data = ReflectionHelper.findField(TextureAtlasSprite.class, "framesTextureData", "field_110976_a");
        Map<?, ?> sprites = (Map<?, ?>) uploaded.get(atlas);
        PackedFrame.Encoder encoder = new PackedFrame.Encoder();
        int empty = 0;
        int packed = 0;
        long saved = 0;
        for (Object value : sprites.values()) {
            if (value == null || value.getClass() != TextureAtlasSprite.class) continue;
            TextureAtlasSprite sprite = (TextureAtlasSprite) value;
            if (sprite.hasAnimationMetadata() || "missingno".equals(sprite.getIconName())) continue;
            Object frames = data.get(sprite);
            if (frames == null || frames.getClass() != ArrayList.class) continue;
            ArrayList<?> list = (ArrayList<?>) frames;
            if (list.isEmpty()) {
                // Vanilla normally clears the elements but retains the backing array.
                list.trimToSize();
                empty++;
            } else if (list.size() == 1 && list.get(0) instanceof int[][]) {
                PackedFrame frame = encoder.pack((int[][]) list.get(0));
                if (frame == null) continue;
                saved += frame.payloadSavings();
                data.set(sprite, frame);
                packed++;
            }
        }
        if (debugLogs) LOG.info("TexturePixelRelease: sprites={}, alreadyEmpty={}, packed={}, estimatedPayloadSaved={} bytes",
            sprites.size(), empty, packed, saved);
    }
}
