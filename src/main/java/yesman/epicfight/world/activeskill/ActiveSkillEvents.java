package yesman.epicfight.world.activeskill;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.lwjgl.glfw.GLFW;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPCastActiveSkill;
import yesman.epicfight.network.server.SPActiveSkillSync;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles Active Skill Point progression (start with 1 free, +1 every 4 XP levels),
 * server-side Mana regeneration (+8/s up to 100), cooldown ticking, and Q/E/R/T/G hotkeys.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID)
public final class ActiveSkillEvents {
    private ActiveSkillEvents() {}

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sync(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PlayerActiveSkillData.clearServerCooldowns(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            PlayerActiveSkillData.setMana(sp, PlayerActiveSkillData.getMaxMana(sp));
            sync(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.getOriginal().getPersistentData().contains(PlayerActiveSkillData.TAG_ROOT, Tag.TAG_COMPOUND)) {
            event.getEntity().getPersistentData().put(
                    PlayerActiveSkillData.TAG_ROOT,
                    event.getOriginal().getPersistentData().getCompound(PlayerActiveSkillData.TAG_ROOT).copy()
            );
        }
    }

    @SubscribeEvent
    public static void onLevelChange(PlayerXpEvent.LevelChange event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            int newLevel = sp.experienceLevel + event.getLevels();
            int lastLevel = PlayerActiveSkillData.getLastTrackedLevel(sp);
            if (newLevel > lastLevel) {
                int earned = (newLevel / 4) - (lastLevel / 4);
                if (earned > 0) {
                    PlayerActiveSkillData.addPoints(sp, earned);
                }
                PlayerActiveSkillData.setLastTrackedLevel(sp, newLevel);
                sync(sp);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        PlayerActiveSkillData.tickServerCooldowns(sp.getUUID());
        float mana = PlayerActiveSkillData.getMana(sp);
        float maxMana = PlayerActiveSkillData.getMaxMana(sp);
        if (mana < maxMana) {
            PlayerActiveSkillData.setMana(sp, mana + PlayerActiveSkillData.MANA_REGEN_PER_TICK);
        }
        // Periodic lightweight sync every 10 ticks (0.5s) to prevent any drift
        if (sp.tickCount % 10 == 0) {
            sync(sp);
        }
    }

    public static void sync(ServerPlayer sp) {
        List<String> slots = PlayerActiveSkillData.getSlots(sp);
        List<Integer> cds = PlayerActiveSkillData.getServerCooldownList(sp.getUUID());
        List<Integer> maxCds = new ArrayList<>(ActiveSkillCatalog.SLOT_COUNT);
        for (int i = 0; i < ActiveSkillCatalog.SLOT_COUNT; i++) {
            ActiveSkillCatalog.Entry entry = ActiveSkillCatalog.get(slots.get(i));
            maxCds.add(entry != null ? entry.cooldownTicks() : 1);
        }
        EpicFightNetworkManager.sendToPlayer(
                new SPActiveSkillSync(
                        PlayerActiveSkillData.getPoints(sp),
                        PlayerActiveSkillData.getMana(sp),
                        PlayerActiveSkillData.getMaxMana(sp),
                        new ArrayList<>(PlayerActiveSkillData.getUnlocked(sp)),
                        slots,
                        cds,
                        maxCds
                ),
                sp
        );
    }

    @EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
    public static final class Client {
        private Client() {}

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                PlayerActiveSkillData.tickClient();
            }
        }

        @SubscribeEvent
        public static void onKeyInput(InputEvent.Key event) {
            if (event.getAction() != GLFW.GLFW_PRESS) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (mc.screen != null || player == null || player.isCreative() || player.isSpectator()) {
                return;
            }
            int slot = switch (event.getKey()) {
                case GLFW.GLFW_KEY_Q -> 0;
                case GLFW.GLFW_KEY_E -> 1;
                case GLFW.GLFW_KEY_R -> 2;
                case GLFW.GLFW_KEY_T -> 3;
                case GLFW.GLFW_KEY_G -> 4;
                default -> -1;
            };
            if (slot >= 0) {
                String skillId = PlayerActiveSkillData.getClientSlotSkill(slot);
                ActiveSkillCatalog.Entry entry = ActiveSkillCatalog.get(skillId);
                if (entry != null
                        && PlayerActiveSkillData.getClientSlotCooldown(slot) <= 0
                        && PlayerActiveSkillData.getClientMana() >= entry.manaCost()) {
                    // Always draw weapons/shields from back immediately before executing skill!
                    yesman.epicfight.world.inventory.WeaponSheatheManager.markCombatActivity();
                    if (yesman.epicfight.world.inventory.WeaponSheatheManager.isClientSheathed()) {
                        yesman.epicfight.world.inventory.WeaponSheatheManager.unsheathe(true);
                    }
                    EpicFightNetworkManager.sendToServer(new CPCastActiveSkill(slot));
                }
            }
        }
    }
}
