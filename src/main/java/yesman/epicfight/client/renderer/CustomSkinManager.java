package yesman.epicfight.client.renderer;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.world.character.SkinTone;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

public final class CustomSkinManager {
    private static final ResourceLocation BASE_SKIN = EpicFightMod.identifier("textures/entity/default_player_skin.png");
    private static final Map<SkinTone, ResourceLocation> CACHE = new EnumMap<>(SkinTone.class);

    private CustomSkinManager() {
    }

    public static ResourceLocation getSkinTexture(SkinTone tone) {
        if (tone == null) {
            return BASE_SKIN;
        }
        return CACHE.computeIfAbsent(tone, CustomSkinManager::createRecoloredSkin);
    }

    private static ResourceLocation createRecoloredSkin(SkinTone tone) {
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(BASE_SKIN);
            if (res.isEmpty()) {
                return BASE_SKIN;
            }
            try (InputStream is = res.get().open()) {
                NativeImage image = NativeImage.read(is);
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int abgr = image.getPixelRGBA(x, y);
                        int a = FastColor.ABGR32.alpha(abgr);
                        if (a > 0) {
                            int srcR = FastColor.ABGR32.red(abgr);
                            int srcG = FastColor.ABGR32.green(abgr);
                            int srcB = FastColor.ABGR32.blue(abgr);
                            // Convert to grayscale luminance first (foliage-style), then apply target skin tone
                            float lum = (0.299F * srcR + 0.587F * srcG + 0.114F * srcB) / 255.0F;
                            float shade = Mth.clamp(lum * 1.25F, 0.0F, 1.0F);
                            int r = Mth.clamp(Math.round(tone.getTargetR() * shade), 0, 255);
                            int g = Mth.clamp(Math.round(tone.getTargetG() * shade), 0, 255);
                            int b = Mth.clamp(Math.round(tone.getTargetB() * shade), 0, 255);
                            image.setPixelRGBA(x, y, FastColor.ABGR32.color(a, b, g, r));
                        }
                    }
                }
                DynamicTexture texture = new DynamicTexture(image);
                ResourceLocation id = EpicFightMod.identifier("dynamic_skin_" + tone.getId());
                Minecraft.getInstance().getTextureManager().register(id, texture);
                return id;
            }
        } catch (IOException e) {
            return BASE_SKIN;
        }
    }
}
