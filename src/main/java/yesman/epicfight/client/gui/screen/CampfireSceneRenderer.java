package yesman.epicfight.client.gui.screen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Purely client-side isolated 3D campfire forest diorama rendered behind CharacterCreationScreen.
 * Never modifies the real world and is 100% private per player in both Singleplayer and Multiplayer.
 */
public class CampfireSceneRenderer {
    private static final float FIRE_X = -1.05F;
    private static final float FIRE_Y = 0.0F;
    private static final float FIRE_Z = -0.35F;

    private static final float HERO_X = 0.25F;
    private static final float HERO_Y = 0.0F;
    private static final float HERO_Z = 0.0F;

    private static final int STAR_COUNT = 110;
    private static final int SMOKE_PUFFS = 10;
    private static final int EMBER_COUNT = 10;

    private static final ResourceLocation[] SMOKE_TEXTURES = new ResourceLocation[12];
    static {
        for (int i = 0; i < 12; i++) {
            SMOKE_TEXTURES[i] = ResourceLocation.withDefaultNamespace("textures/particle/big_smoke_" + i + ".png");
        }
    }

    private final List<SceneBlock> sceneBlocks = new ArrayList<>();
    private final float[] starX = new float[STAR_COUNT];
    private final float[] starY = new float[STAR_COUNT];
    private final float[] starPhase = new float[STAR_COUNT];
    private final float[] starSize = new float[STAR_COUNT];

    private final SmokePuff[] smokePuffs = new SmokePuff[SMOKE_PUFFS];
    private final Ember[] embers = new Ember[EMBER_COUNT];
    private final long startNanos = System.nanoTime();
    private boolean built = false;

    private record SceneBlock(int x, int y, int z, BlockState state, boolean cutout, boolean grassTint) {}

    private static class SmokePuff {
        float age;
        float life;
        float driftX;
        float driftZ;
        float spinSeed;
        float baseScale;
    }

    private static class Ember {
        float age;
        float life;
        float offsetX;
        float offsetZ;
        float speed;
        float phase;
    }

    public CampfireSceneRenderer() {
        Random rng = new Random(20261219L);
        for (int i = 0; i < STAR_COUNT; i++) {
            this.starX[i] = rng.nextFloat();
            this.starY[i] = rng.nextFloat() * 0.62F;
            this.starPhase[i] = rng.nextFloat() * Mth.TWO_PI;
            this.starSize[i] = rng.nextFloat() < 0.16F ? 1.8F : 1.0F;
        }
        for (int i = 0; i < SMOKE_PUFFS; i++) {
            SmokePuff p = new SmokePuff();
            p.life = 5.4F + rng.nextFloat() * 1.6F;
            p.age = (i / (float) SMOKE_PUFFS) * p.life;
            p.driftX = (rng.nextFloat() - 0.5F) * 0.42F;
            p.driftZ = (rng.nextFloat() - 0.5F) * 0.25F;
            p.spinSeed = rng.nextFloat() * Mth.TWO_PI;
            p.baseScale = 0.22F + rng.nextFloat() * 0.10F;
            this.smokePuffs[i] = p;
        }
        for (int i = 0; i < EMBER_COUNT; i++) {
            Ember e = new Ember();
            e.life = 1.8F + rng.nextFloat() * 1.8F;
            e.age = rng.nextFloat() * e.life;
            e.offsetX = (rng.nextFloat() - 0.5F) * 0.42F;
            e.offsetZ = (rng.nextFloat() - 0.5F) * 0.42F;
            e.speed = 0.65F + rng.nextFloat() * 0.65F;
            e.phase = rng.nextFloat() * Mth.TWO_PI;
            this.embers[i] = e;
        }
    }

    private void ensureBuilt() {
        if (this.built) return;
        this.built = true;
        this.sceneBlocks.clear();
        Random rng = new Random(918273L);

        // 1. Forest floor terrain (uneven mossy clearing sloping up gently in the back)
        for (int x = -11; x <= 11; x++) {
            for (int z = -12; z <= 3; z++) {
                float dist = Mth.sqrt(x * x + z * z);
                if (dist > 13.5F) continue;

                int topY = -1;
                // Keep foreground slightly lower on the left to match campfire framing
                if (x <= -3 && z >= 1) {
                    topY = -2;
                }
                // Slight rise deep in the forest behind
                if (z <= -8 && rng.nextFloat() < 0.42F) {
                    topY = 0;
                }
                if (z == 2 && x >= -2 && x <= 3) {
                    topY = -1;
                }

                double r = rng.nextDouble();
                BlockState ground = Blocks.GRASS_BLOCK.defaultBlockState();
                boolean tinted = true;
                if (Math.hypot(x - FIRE_X, z - FIRE_Z) < 1.35 && topY == -1) {
                    ground = r < 0.65 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.PODZOL.defaultBlockState();
                    tinted = false;
                } else if (r < 0.14) {
                    ground = Blocks.PODZOL.defaultBlockState();
                    tinted = false;
                } else if (r < 0.22) {
                    ground = Blocks.MOSS_BLOCK.defaultBlockState();
                    tinted = false;
                }
                this.sceneBlocks.add(new SceneBlock(x, topY, z, ground, false, tinted));
                // Sub-layer dirt so edges never float visibly
                if (z >= 0 || topY == 0) {
                    this.sceneBlocks.add(new SceneBlock(x, topY - 1, z, Blocks.DIRT.defaultBlockState(), false, false));
                }

                // Scattered lush grass, ferns & occasional wildflowers (kept away from fire center & hero camera path)
                float fireDist = Mth.sqrt((x - FIRE_X) * (x - FIRE_X) + (z - FIRE_Z) * (z - FIRE_Z));
                float heroDist = Mth.sqrt((x - HERO_X) * (x - HERO_X) + (z - HERO_Z) * (z - HERO_Z));
                if (z <= 1 && fireDist > 1.05F && !(x == 0 && z == 1) && !(x == 1 && z == 1)) {
                    float chance = heroDist < 2.2F ? 0.62F : 0.72F;
                    if (rng.nextFloat() < chance) {
                        float fr = rng.nextFloat();
                        if (fr < 0.56F) {
                            this.sceneBlocks.add(new SceneBlock(x, topY + 1, z, Blocks.SHORT_GRASS.defaultBlockState(), true, true));
                        } else if (fr < 0.80F) {
                            this.sceneBlocks.add(new SceneBlock(x, topY + 1, z, Blocks.FERN.defaultBlockState(), true, true));
                        } else if (fr < 0.90F && fireDist > 1.8F && heroDist > 1.6F && z <= -1) {
                            this.sceneBlocks.add(new SceneBlock(x, topY + 1, z, Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), true, true));
                            this.sceneBlocks.add(new SceneBlock(x, topY + 2, z, Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), true, true));
                        } else if (fr < 0.95F) {
                            this.sceneBlocks.add(new SceneBlock(x, topY + 1, z, Blocks.POPPY.defaultBlockState(), true, false));
                        } else {
                            this.sceneBlocks.add(new SceneBlock(x, topY + 1, z, Blocks.CORNFLOWER.defaultBlockState(), true, false));
                        }
                    }
                }
            }
        }

        // 2. Decorative mossy stone & log props framing the clearing
        this.sceneBlocks.add(new SceneBlock(-3, 0, -2, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), false, false));
        this.sceneBlocks.add(new SceneBlock(3, 0, -3, Blocks.SPRUCE_LOG.defaultBlockState(), false, false));
        this.sceneBlocks.add(new SceneBlock(-4, 0, -5, Blocks.SWEET_BERRY_BUSH.defaultBlockState(), true, false));
        this.sceneBlocks.add(new SceneBlock(2, 0, -4, Blocks.FERN.defaultBlockState(), true, true));

        // 3. Framing Spruce Trees (leaves center-left sky open for rising smoke column!)
        addSpruceTree(3, 0, -3, 7, rng);   // Hero right-side framing tree (matches reference!)
        addSpruceTree(6, 0, -5, 8, rng);   // Far right dense spruce
        addSpruceTree(5, 0, -1, 6, rng);   // Right foreground edge
        addSpruceTree(-5, 0, -3, 7, rng);  // Far left framing tree
        addSpruceTree(-8, 0, -6, 9, rng);  // Deep left forest
        addSpruceTree(-4, 0, -8, 8, rng);  // Mid-left background
        addSpruceTree(0, 0, -9, 7, rng);   // Center distant silhouette
        addSpruceTree(3, 0, -10, 9, rng);  // Right background canopy
        addSpruceTree(-7, 0, -2, 6, rng);  // Outer left silhouette
        addSpruceTree(8, 0, -8, 8, rng);   // Outer right silhouette
        addSpruceTree(-2, 0, -11, 8, rng); // Far background behind hero
    }

    private void addSpruceTree(int tx, int baseY, int tz, int height, Random rng) {
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState();

        for (int y = 0; y < height; y++) {
            this.sceneBlocks.add(new SceneBlock(tx, baseY + y, tz, log, false, false));
        }
        // Conical spruce foliage tiers
        int topY = baseY + height;
        this.sceneBlocks.add(new SceneBlock(tx, topY, tz, leaves, true, true));
        this.sceneBlocks.add(new SceneBlock(tx, topY + 1, tz, leaves, true, true));

        int leafStart = baseY + 2;
        for (int y = leafStart; y < topY; y++) {
            int layer = y - leafStart;
            int radius = (layer % 2 == 0) ? 2 : 1;
            if (y == topY - 1) radius = 1;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    int manhattan = Math.abs(dx) + Math.abs(dz);
                    if (radius == 2 && Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                    if (radius == 1 && manhattan == 2 && rng.nextFloat() < 0.35F) continue;
                    this.sceneBlocks.add(new SceneBlock(tx + dx, y, tz + dz, leaves, true, true));
                }
            }
        }
    }

    public void render(
            GuiGraphics guiGraphics,
            int screenW,
            int screenH,
            RemotePlayer heroEntity,
            float heroYaw,
            float heroPitch,
            float heroHeightScale,
            float zoomProgress
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        this.ensureBuilt();

        float time = (System.nanoTime() - this.startNanos) / 1_000_000_000.0F;
        float flicker = 0.90F + 0.10F * Mth.sin(time * 9.3F) + 0.05F * Mth.sin(time * 17.7F);

        // 1. Paint deep starry night sky behind everything (opaque so real world is 100% hidden)
        renderNightSky(guiGraphics, screenW, screenH, time);
        guiGraphics.flush();

        // 2. Save current GUI projection & modelview matrices
        Matrix4f savedProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting savedSorting = RenderSystem.getVertexSorting();
        Matrix4fStack mvStack = RenderSystem.getModelViewStack();
        mvStack.pushMatrix();
        mvStack.identity();
        RenderSystem.applyModelViewMatrix();

        // 3. Push true 3D perspective projection for the forest + campfire diorama
        float aspect = (float) screenW / Math.max(1.0F, (float) screenH);
        float fovRad = (float) Math.toRadians(Mth.lerp(zoomProgress, 52.0F, 36.0F));
        Matrix4f proj = new Matrix4f().perspective(fovRad, aspect, 0.08F, 80.0F);
        RenderSystem.setProjectionMatrix(proj, VertexSorting.DISTANCE_TO_ORIGIN);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();

        // Smooth breathing camera that pushes gently toward the face on zoom
        float driftX = Mth.sin(time * 0.42F) * 0.035F;
        float driftY = Mth.sin(time * 0.61F) * 0.02F;

        float camX = Mth.lerp(zoomProgress, 0.02F, HERO_X + 0.02F) + driftX;
        float camY = Mth.lerp(zoomProgress, 1.38F, 1.56F * heroHeightScale) + driftY;
        float camZ = Mth.lerp(zoomProgress, 4.65F, 1.75F);

        float targetX = Mth.lerp(zoomProgress, -0.08F, HERO_X);
        float targetY = Mth.lerp(zoomProgress, 1.15F, 1.48F * heroHeightScale);
        float targetZ = 0.0F;

        PoseStack pose = new PoseStack();
        pose.mulPose(new Matrix4f().lookAt(camX, camY, camZ, targetX, targetY, targetZ, 0.0F, 1.0F, 0.0F));

        // 4. Render 3D forest blocks & campfire using real Minecraft block renderer (supports active resource pack!)
        BlockRenderDispatcher brd = mc.getBlockRenderer();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Lighting.setupLevel();
        RenderSystem.setShaderLights(
                new Vector3f(-0.75F, 0.45F, 0.28F).normalize(),
                new Vector3f(0.45F, 0.60F, -0.65F).normalize()
        );

        for (SceneBlock sb : this.sceneBlocks) {
            float bx = sb.x + 0.5F;
            float by = sb.y + 0.5F;
            float bz = sb.z + 0.5F;
            float[] tint = computeBlockTint(bx, by, bz, sb.grassTint, flicker);

            pose.pushPose();
            pose.translate(sb.x, sb.y, sb.z);
            RenderType rt = sb.cutout ? RenderType.cutout() : RenderType.solid();
            VertexConsumer baseVc = buffers.getBuffer(rt);
            renderSingleBlockTinted(brd, sb.state, pose, baseVc, tint[0], tint[1], tint[2], sb.grassTint);
            pose.popPose();
        }

        // Render the real lit Campfire block at (FIRE_X, FIRE_Y, FIRE_Z)
        pose.pushPose();
        pose.translate(FIRE_X - 0.5F, FIRE_Y, FIRE_Z - 0.5F);
        renderSingleBlockTinted(brd, Blocks.CAMPFIRE.defaultBlockState(), pose, buffers.getBuffer(RenderType.cutout()), 1.0F, 0.86F * flicker, 0.68F * flicker, false);
        pose.popPose();

        buffers.endBatch(RenderType.solid());
        buffers.endBatch(RenderType.cutout());

        // 5. Render soft contact shadow under hero & warm orange light pool beneath campfire
        renderGroundDecals(pose, time, flicker);

        // 6. Render Hero Character directly inside the SAME 3D perspective scene!
        if (heroEntity != null) {
            renderHeroInScene(pose, buffers, heroEntity, heroYaw, heroPitch, heroHeightScale, flicker, time);
            buffers.endBatch();
        }

        // 7. Render animated campfire flame tongues, rising cozy smoke column, and floating embers
        renderCampfireParticles(pose, camX, camY, camZ, time, flicker);

        // 8. Restore GUI projection & lighting state completely cleanly
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.setProjectionMatrix(savedProj, savedSorting);
        mvStack.popMatrix();
        RenderSystem.applyModelViewMatrix();
        Lighting.setupFor3DItems();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    private void renderNightSky(GuiGraphics g, int w, int h, float time) {
        // Deep night sky gradient with subtle cool forest horizon haze
        g.fillGradient(0, 0, w, (int) (h * 0.72F), 0xFF04060D, 0xFF0B111C);
        g.fillGradient(0, (int) (h * 0.72F), w, h, 0xFF0B111C, 0xFF06090D);

        // Twinkling stars across the upper sky
        for (int i = 0; i < STAR_COUNT; i++) {
            float twinkle = 0.45F + 0.55F * (0.5F + 0.5F * Mth.sin(time * 1.8F + this.starPhase[i]));
            int alpha = Mth.clamp((int) (twinkle * 190.0F), 30, 220);
            int sx = (int) (this.starX[i] * w);
            int sy = (int) (this.starY[i] * h);
            int sz = this.starSize[i] > 1.4F ? 2 : 1;
            int col = (alpha << 24) | 0xD8E4FF;
            g.fill(sx, sy, sx + sz, sy + sz, col);
        }
    }

    private static float[] computeBlockTint(float bx, float by, float bz, boolean grassTint, float flicker) {
        // Base cool night forest ambient
        float r = 0.20F;
        float g = 0.23F;
        float b = 0.29F;

        // Distance fade deep into the background woods
        float camDist = Mth.sqrt(bx * bx + (bz + 0.5F) * (bz + 0.5F));
        float distFade = Mth.clamp(1.0F - (camDist - 4.0F) * 0.085F, 0.34F, 1.0F);
        r *= distFade;
        g *= distFade;
        b *= distFade;

        // Warm flickering campfire radial light
        float dx = bx - FIRE_X;
        float dy = by - (FIRE_Y + 0.45F);
        float dz = bz - FIRE_Z;
        float d2 = dx * dx + dy * dy + dz * dz;
        float fireLight = (1.0F / (1.0F + d2 * 0.24F)) * flicker;
        r += fireLight * 1.06F;
        g += fireLight * 0.64F;
        b += fireLight * 0.26F;

        return new float[]{
                Mth.clamp(r, 0.06F, 1.18F),
                Mth.clamp(g, 0.07F, 1.06F),
                Mth.clamp(b, 0.08F, 0.96F)
        };
    }

    private static void renderSingleBlockTinted(BlockRenderDispatcher brd, BlockState state, PoseStack pose, VertexConsumer baseVc, float rMul, float gMul, float bMul, boolean biomeTintable) {
        BakedModel model = brd.getBlockModel(state);
        RandomSource rand = RandomSource.create(42L);
        int light = LightTexture.FULL_BRIGHT;
        VertexConsumer untintedVc = new TintedVertexConsumer(baseVc, rMul, gMul, bMul);
        VertexConsumer tintedVc = biomeTintable
                ? new TintedVertexConsumer(baseVc, rMul * 0.66F, gMul * 0.98F, bMul * 0.56F)
                : untintedVc;
        for (Direction dir : Direction.values()) {
            rand.setSeed(42L);
            for (var quad : model.getQuads(state, dir, rand, ModelData.EMPTY, null)) {
                VertexConsumer vc = (biomeTintable && quad.isTinted()) ? tintedVc : untintedVc;
                vc.putBulkData(pose.last(), quad, 1.0F, 1.0F, 1.0F, 1.0F, light, OverlayTexture.NO_OVERLAY);
            }
        }
        rand.setSeed(42L);
        for (var quad : model.getQuads(state, null, rand, ModelData.EMPTY, null)) {
            VertexConsumer vc = (biomeTintable && quad.isTinted()) ? tintedVc : untintedVc;
            vc.putBulkData(pose.last(), quad, 1.0F, 1.0F, 1.0F, 1.0F, light, OverlayTexture.NO_OVERLAY);
        }
    }

    private void renderHeroInScene(
            PoseStack pose,
            MultiBufferSource.BufferSource buffers,
            RemotePlayer entity,
            float yaw,
            float pitch,
            float heightScale,
            float flicker,
            float time
    ) {
        // Gentle calm breathing idle + subtle head warmth
        float breathe = Mth.sin(time * 1.9F) * 0.008F;

        PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(entity, PlayerPatch.class);
        if (patch != null) {
            patch.setModelYRot(yaw, false);
            patch.setYRotO(yaw);
        }

        entity.yBodyRot = yaw;
        entity.yBodyRotO = yaw;
        entity.setYRot(yaw);
        entity.yRotO = yaw;
        entity.yHeadRot = yaw;
        entity.yHeadRotO = yaw;
        entity.setXRot(pitch);
        entity.xRotO = pitch;

        // Warm flickering orange key light from the campfire (left) + cool moonlight rim (right/back)
        float keyR = 1.0F;
        float keyG = 0.80F * flicker;
        float keyB = 0.62F * flicker;
        RenderSystem.setShaderLights(
                new Vector3f(-0.85F, 0.25F, 0.35F).normalize(),
                new Vector3f(0.60F, 0.55F, -0.58F).normalize()
        );
        RenderSystem.setShaderColor(keyR, keyG, keyB, 1.0F);

        pose.pushPose();
        pose.translate(HERO_X, HERO_Y + breathe, HERO_Z);
        // Scale hero height cleanly around feet
        pose.scale(heightScale, heightScale, heightScale);

        EntityRenderDispatcher erd = Minecraft.getInstance().getEntityRenderDispatcher();
        erd.setRenderShadow(false);
        int light = LightTexture.pack(12, 6);
        erd.render(entity, 0.0D, 0.0D, 0.0D, yaw, 1.0F, pose, buffers, light);
        pose.popPose();

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void renderGroundDecals(PoseStack pose, float time, float flicker) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        // Warm orange flickering campfire glow pool on the ground
        float glowRadius = 2.65F + 0.14F * Mth.sin(time * 7.2F);
        renderRadialDisc(pose, FIRE_X, 0.015F, FIRE_Z, glowRadius, 1.0F, 0.46F, 0.10F, 0.34F * flicker);

        // Soft dark contact shadow under the hero's feet
        renderRadialDisc(pose, HERO_X, 0.02F, HERO_Z, 0.58F, 0.02F, 0.02F, 0.04F, 0.62F);

        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static void renderRadialDisc(PoseStack pose, float cx, float cy, float cz, float radius, float r, float g, float b, float centerAlpha) {
        Matrix4f mat = pose.last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        bb.addVertex(mat, cx, cy, cz).setColor(r, g, b, centerAlpha);
        int segs = 24;
        for (int i = 0; i <= segs; i++) {
            float a = (i / (float) segs) * Mth.TWO_PI;
            bb.addVertex(mat, cx + Mth.cos(a) * radius, cy, cz + Mth.sin(a) * radius).setColor(r, g, b, 0.0F);
        }
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }

    private void renderCampfireParticles(PoseStack pose, float camX, float camY, float camZ, float time, float flicker) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        // 1. Subtle cozy rising campfire smoke using real Minecraft big_smoke_0..11 textures (respects resource packs!)
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        for (SmokePuff p : this.smokePuffs) {
            float t = ((p.age + time) % p.life) / p.life; // 0 -> 1
            float y = FIRE_Y + 0.58F + t * 5.2F;
            float curl = Mth.sin(time * 0.85F + p.spinSeed + t * 4.2F) * 0.18F * t;
            float x = FIRE_X + p.driftX * t * 1.5F + curl;
            float z = FIRE_Z + p.driftZ * t;
            float size = p.baseScale * (0.78F + t * 1.25F);
            float alpha = t < 0.15F ? (t / 0.15F) * 0.48F : (1.0F - (t - 0.15F) / 0.85F) * 0.48F;
            float shade = Mth.lerp(t, 0.88F, 0.55F);
            float warm = Mth.clamp(1.0F - t * 4.5F, 0.0F, 1.0F) * 0.28F * flicker;

            int frame = Mth.clamp((int) (t * 11.99F), 0, 11);
            RenderSystem.setShaderTexture(0, SMOKE_TEXTURES[frame]);
            renderTexturedBillboardQuad(pose, x, y, z, camX, camY, camZ, size, size,
                    Mth.clamp(shade + warm, 0.0F, 1.0F),
                    Mth.clamp(shade + warm * 0.45F, 0.0F, 1.0F),
                    shade,
                    alpha);
        }

        // 2. Soft circular radial glow around the real animated campfire flames (ZERO square edges!)
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        renderRadialBillboard(pose, FIRE_X, FIRE_Y + 0.46F, FIRE_Z, camX, camY, camZ, 0.88F, 1.0F, 0.48F, 0.12F, 0.22F * flicker);

        // 3. Subtle drifting glowing embers
        for (Ember e : this.embers) {
            float t = ((e.age + time) % e.life) / e.life;
            float y = FIRE_Y + 0.46F + t * 2.2F * e.speed;
            float x = FIRE_X + e.offsetX + Mth.sin(time * 2.4F + e.phase + t * 4.8F) * 0.16F;
            float z = FIRE_Z + e.offsetZ + Mth.cos(time * 1.9F + e.phase) * 0.10F;
            float alpha = (1.0F - t) * 0.85F;
            renderBillboardQuad(pose, x, y, z, camX, camY, camZ, 0.022F, 0.022F, 1.0F, 0.72F - t * 0.35F, 0.18F, alpha);
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void renderTexturedBillboardQuad(
            PoseStack pose,
            float x, float y, float z,
            float camX, float camY, float camZ,
            float halfW, float halfH,
            float r, float g, float b, float a
    ) {
        float dx = camX - x;
        float dz = camZ - z;
        float yaw = (float) Math.atan2(dx, dz);

        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotation(yaw));
        Matrix4f mat = pose.last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        bb.addVertex(mat, -halfW, -halfH, 0.0F).setUv(0.0F, 1.0F).setColor(r, g, b, a);
        bb.addVertex(mat,  halfW, -halfH, 0.0F).setUv(1.0F, 1.0F).setColor(r, g, b, a);
        bb.addVertex(mat,  halfW,  halfH, 0.0F).setUv(1.0F, 0.0F).setColor(r, g, b, a);
        bb.addVertex(mat, -halfW,  halfH, 0.0F).setUv(0.0F, 0.0F).setColor(r, g, b, a);
        BufferUploader.drawWithShader(bb.buildOrThrow());
        pose.popPose();
    }

    private static void renderRadialBillboard(
            PoseStack pose,
            float x, float y, float z,
            float camX, float camY, float camZ,
            float radius, float r, float g, float b, float centerAlpha
    ) {
        float dx = camX - x;
        float dz = camZ - z;
        float yaw = (float) Math.atan2(dx, dz);

        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotation(yaw));
        Matrix4f mat = pose.last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        bb.addVertex(mat, 0.0F, 0.0F, 0.0F).setColor(r, g, b, centerAlpha);
        int segs = 24;
        for (int i = 0; i <= segs; i++) {
            float a = (i / (float) segs) * Mth.TWO_PI;
            bb.addVertex(mat, Mth.cos(a) * radius, Mth.sin(a) * radius, 0.0F).setColor(r, g, b, 0.0F);
        }
        BufferUploader.drawWithShader(bb.buildOrThrow());
        pose.popPose();
    }

    private static void renderBillboardQuad(
            PoseStack pose,
            float x, float y, float z,
            float camX, float camY, float camZ,
            float halfW, float halfH,
            float r, float g, float b, float a
    ) {
        float dx = camX - x;
        float dz = camZ - z;
        float yaw = (float) Math.atan2(dx, dz);

        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotation(yaw));
        Matrix4f mat = pose.last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        bb.addVertex(mat, -halfW, -halfH, 0.0F).setColor(r, g, b, a);
        bb.addVertex(mat,  halfW, -halfH, 0.0F).setColor(r, g, b, a);
        bb.addVertex(mat,  halfW,  halfH, 0.0F).setColor(r, g, b, a);
        bb.addVertex(mat, -halfW,  halfH, 0.0F).setColor(r, g, b, a);
        BufferUploader.drawWithShader(bb.buildOrThrow());
        pose.popPose();
    }

    /** Wraps a VertexConsumer and multiplies RGB by night/campfire tint. */
    private static class TintedVertexConsumer implements VertexConsumer {
        private final VertexConsumer delegate;
        private final float rMul;
        private final float gMul;
        private final float bMul;

        TintedVertexConsumer(VertexConsumer delegate, float rMul, float gMul, float bMul) {
            this.delegate = delegate;
            this.rMul = rMul;
            this.gMul = gMul;
            this.bMul = bMul;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this.delegate.addVertex(x, y, z);
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            int nr = Mth.clamp((int) (r * this.rMul), 0, 255);
            int ng = Mth.clamp((int) (g * this.gMul), 0, 255);
            int nb = Mth.clamp((int) (b * this.bMul), 0, 255);
            return this.delegate.setColor(nr, ng, nb, a);
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this.delegate.setUv(u, v);
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this.delegate.setUv1(u, v);
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this.delegate.setUv2(u, v);
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this.delegate.setNormal(x, y, z);
        }
    }
}
