package yesman.epicfight.client.gui;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import yesman.epicfight.main.EpicFightMod;

/**
 * Smooth decaying camera shake driven by server-triggered skill impacts.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
public final class CameraShakeClient {
    private static float intensity = 0.0F;
    private static long startMs = 0L;
    private static long durationMs = 1L;

    private CameraShakeClient() {}

    public static void trigger(float newIntensity, float durationSec) {
        if (newIntensity <= 0.0F || durationSec <= 0.0F) return;
        long now = System.currentTimeMillis();
        float remaining = getCurrentStrength(now);
        if (newIntensity >= remaining) {
            intensity = Math.min(4.0F, newIntensity);
            startMs = now;
            durationMs = Math.max(40L, (long) (durationSec * 1000.0F));
        }
    }

    private static float getCurrentStrength(long now) {
        long elapsed = now - startMs;
        if (elapsed >= durationMs || intensity <= 0.0F) return 0.0F;
        float t = 1.0F - (elapsed / (float) durationMs);
        return intensity * t * t;
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        long now = System.currentTimeMillis();
        float s = getCurrentStrength(now);
        if (s <= 0.005F) return;

        double phase = now * 0.065D;
        float pitchOff = (float) (Math.sin(phase * 1.7D) * s * 1.45F);
        float yawOff = (float) (Math.cos(phase * 1.3D) * s * 1.15F);
        float rollOff = (float) (Math.sin(phase * 2.1D) * s * 0.85F);
        event.setPitch(event.getPitch() + pitchOff);
        event.setYaw(event.getYaw() + yawOff);
        event.setRoll(event.getRoll() + rollOff);
    }
}
