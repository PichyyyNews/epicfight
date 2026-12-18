package yesman.epicfight.client.renderer;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.world.character.EyeColor;
import yesman.epicfight.world.character.FaceStyle;
import yesman.epicfight.world.character.SkinTone;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class CustomSkinManager {
    private static final ResourceLocation BASE_SKIN = EpicFightMod.identifier("textures/entity/default_player_skin.png");
    private static final Map<String, ResourceLocation> CACHE = new ConcurrentHashMap<>();

    private CustomSkinManager() {
    }

    public static ResourceLocation getSkinTexture(SkinTone tone, FaceStyle face, EyeColor eyeColor) {
        SkinTone safeTone = tone != null ? tone : SkinTone.NORMAL;
        FaceStyle safeFace = face != null ? face : FaceStyle.SHARP_EYES;
        EyeColor safeEye = eyeColor != null ? eyeColor : EyeColor.BLACK;
        String key = safeTone.getId() + "_" + safeFace.getId() + "_" + safeEye.getId();
        return CACHE.computeIfAbsent(key, k -> createRecoloredSkin(safeTone, safeFace, safeEye));
    }

    private static ResourceLocation createRecoloredSkin(SkinTone tone, FaceStyle face, EyeColor eyeColor) {
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(BASE_SKIN);
            if (res.isEmpty()) {
                return BASE_SKIN;
            }
            NativeImage image;
            try (InputStream is = res.get().open()) {
                image = NativeImage.read(is);
            }

            // 1. Grayscale-first recoloring of base skin
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int abgr = image.getPixelRGBA(x, y);
                    int a = FastColor.ABGR32.alpha(abgr);
                    if (a > 0) {
                        int srcR = FastColor.ABGR32.red(abgr);
                        int srcG = FastColor.ABGR32.green(abgr);
                        int srcB = FastColor.ABGR32.blue(abgr);
                        float lum = (0.299F * srcR + 0.587F * srcG + 0.114F * srcB) / 255.0F;
                        float shade = Mth.clamp(lum * 1.25F, 0.0F, 1.0F);
                        int r = Mth.clamp(Math.round(tone.getTargetR() * shade), 0, 255);
                        int g = Mth.clamp(Math.round(tone.getTargetG() * shade), 0, 255);
                        int b = Mth.clamp(Math.round(tone.getTargetB() * shade), 0, 255);
                        image.setPixelRGBA(x, y, FastColor.ABGR32.color(a, b, g, r));
                    }
                }
            }

            // 2. Composite face overlay on top if present (recoloring dark eye pixels with EyeColor while preserving white sclera)
            if (face.getTexture() != null) {
                Optional<Resource> faceRes = Minecraft.getInstance().getResourceManager().getResource(face.getTexture());
                if (faceRes.isPresent()) {
                    try (InputStream fis = faceRes.get().open()) {
                        NativeImage faceImg = NativeImage.read(fis);
                        int w = Math.min(image.getWidth(), faceImg.getWidth());
                        int h = Math.min(image.getHeight(), faceImg.getHeight());
                        for (int y = 0; y < h; y++) {
                            for (int x = 0; x < w; x++) {
                                int srcAbgr = faceImg.getPixelRGBA(x, y);
                                int srcA = FastColor.ABGR32.alpha(srcAbgr);
                                if (srcA > 0) {
                                    int srcR = FastColor.ABGR32.red(srcAbgr);
                                    int srcG = FastColor.ABGR32.green(srcAbgr);
                                    int srcB = FastColor.ABGR32.blue(srcAbgr);
                                    float lum = (0.299F * srcR + 0.587F * srcG + 0.114F * srcB) / 255.0F;
                                    // Dark pixels take EyeColor; white sclera stays bright white
                                    int tintedR = Mth.clamp(Math.round(Mth.lerp(lum, eyeColor.getR(), 255)), 0, 255);
                                    int tintedG = Mth.clamp(Math.round(Mth.lerp(lum, eyeColor.getG(), 255)), 0, 255);
                                    int tintedB = Mth.clamp(Math.round(Mth.lerp(lum, eyeColor.getB(), 255)), 0, 255);

                                    int dstAbgr = image.getPixelRGBA(x, y);
                                    float alpha = srcA / 255.0F;
                                    int outR = Mth.clamp(Math.round(Mth.lerp(alpha, FastColor.ABGR32.red(dstAbgr), tintedR)), 0, 255);
                                    int outG = Mth.clamp(Math.round(Mth.lerp(alpha, FastColor.ABGR32.green(dstAbgr), tintedG)), 0, 255);
                                    int outB = Mth.clamp(Math.round(Mth.lerp(alpha, FastColor.ABGR32.blue(dstAbgr), tintedB)), 0, 255);
                                    int outA = Math.max(FastColor.ABGR32.alpha(dstAbgr), srcA);
                                    image.setPixelRGBA(x, y, FastColor.ABGR32.color(outA, outB, outG, outR));
                                }
                            }
                        }
                        faceImg.close();
                    }
                }
            }

            DynamicTexture texture = new DynamicTexture(image);
            ResourceLocation id = EpicFightMod.identifier("dynamic_skin_" + tone.getId() + "_" + face.getId() + "_" + eyeColor.getId());
            Minecraft.getInstance().getTextureManager().register(id, texture);
            return id;
        } catch (IOException e) {
            return BASE_SKIN;
        }
    }
}
