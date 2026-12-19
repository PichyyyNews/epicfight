package yesman.epicfight.client.renderer.bbmodel;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import yesman.epicfight.main.EpicFightMod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Client-side manager that plays animated .bbmodel VFX directly in the world
 * during AFTER_ENTITIES with fullbright emissive shading and smooth frame interpolation.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
public final class BbModelVfxClient {
    private static final List<Instance> ACTIVE = new ArrayList<>();

    private BbModelVfxClient() {}

    private static final class Instance {
        final ResourceLocation modelLoc;
        final String animation;
        double x, y, z;
        final double yOffset;
        final float yaw;
        final float scale;
        final float durationSec;
        final float speed;
        final int followEntityId;
        final long startMs;

        Instance(ResourceLocation modelLoc, String animation, double x, double y, double z, double yOffset, float yaw, float scale, float durationSec, float speed, int followEntityId) {
            this.modelLoc = modelLoc;
            this.animation = animation;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yOffset = yOffset;
            this.yaw = yaw;
            this.scale = scale;
            this.durationSec = Math.max(0.05F, durationSec);
            this.speed = speed > 0.0F ? speed : 1.0F;
            this.followEntityId = followEntityId;
            this.startMs = System.currentTimeMillis();
        }
    }

    public static void play(String modelPath, String animation, double x, double y, double z, double yOffset, float yaw, float scale, float durationSec, float speed, int followEntityId) {
        ResourceLocation loc = EpicFightMod.identifier(modelPath);
        // Pre-warm cache immediately
        BbModel.getOrLoad(loc);
        synchronized (ACTIVE) {
            ACTIVE.add(new Instance(loc, animation, x, y, z, yOffset, yaw, scale, durationSec, speed, followEntityId));
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            synchronized (ACTIVE) {
                ACTIVE.clear();
            }
            return;
        }

        List<Instance> snapshot;
        long now = System.currentTimeMillis();
        synchronized (ACTIVE) {
            if (ACTIVE.isEmpty()) return;
            Iterator<Instance> it = ACTIVE.iterator();
            while (it.hasNext()) {
                Instance inst = it.next();
                float elapsed = (now - inst.startMs) / 1000.0F;
                if (elapsed >= inst.durationSec) {
                    it.remove();
                }
            }
            if (ACTIVE.isEmpty()) return;
            snapshot = new ArrayList<>(ACTIVE);
        }

        Vec3 cam = event.getCamera().getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);

        RenderSystem.enableDepthTest();
        for (Instance inst : snapshot) {
            BbModel model = BbModel.getOrLoad(inst.modelLoc);
            if (model.isEmpty()) continue;

            double px = inst.x;
            double py = inst.y;
            double pz = inst.z;
            float yaw = inst.yaw;
            if (inst.followEntityId >= 0) {
                Entity ent = mc.level.getEntity(inst.followEntityId);
                if (ent != null) {
                    px = ent.xo + (ent.getX() - ent.xo) * partial;
                    py = ent.yo + (ent.getY() - ent.yo) * partial + inst.yOffset;
                    pz = ent.zo + (ent.getZ() - ent.zo) * partial;
                    // Smoothly rotate with followed entity (especially for Angel Wings & Shield!)
                    if (ent instanceof LivingEntity living) {
                        yaw = Mth.rotLerp(partial, living.yBodyRotO, living.yBodyRot);
                    } else {
                        yaw = Mth.rotLerp(partial, ent.yRotO, ent.getYRot());
                    }
                    // Anchor Angel Wings slightly behind the player's back along live facing
                    if (inst.modelLoc.getPath().contains("wings")) {
                        double rad = Math.toRadians(yaw);
                        double backX = Math.sin(rad) * 0.35D;
                        double backZ = -Math.cos(rad) * 0.35D;
                        px += backX;
                        pz += backZ;
                    }
                }
            }

            float elapsed = ((now - inst.startMs) / 1000.0F) * inst.speed;
            ps.pushPose();
            ps.translate(px - cam.x, py - cam.y, pz - cam.z);
            model.render(ps, buf, inst.animation, elapsed, yaw, inst.scale);
            ps.popPose();
        }
        buf.endBatch();
    }
}
