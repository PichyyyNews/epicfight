package yesman.epicfight.world.skilltree;

import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.server.SPSkillTreeSync;
import yesman.epicfight.network.server.SPSkinToneSync;
import yesman.epicfight.world.character.PlayerCharacterData;

import java.util.ArrayList;

@EventBusSubscriber(modid = EpicFightMod.MODID)
public final class SkillTreeEvents {
    private SkillTreeEvents() {
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            PlayerSkillTreeData.applyAttributes(serverPlayer);
            PlayerCharacterData.applyHeight(serverPlayer);
            sync(serverPlayer);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            PlayerSkillTreeData.applyAttributes(serverPlayer);
            PlayerCharacterData.applyHeight(serverPlayer);
            serverPlayer.setHealth(serverPlayer.getMaxHealth());
            sync(serverPlayer);
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.getOriginal().getPersistentData().contains("epicfight_character", Tag.TAG_COMPOUND)) {
            event.getEntity().getPersistentData().put(
                    "epicfight_character",
                    event.getOriginal().getPersistentData().getCompound("epicfight_character").copy()
            );
        }
        if (event.getOriginal().getPersistentData().contains("epicfight_skill_tree", Tag.TAG_COMPOUND)) {
            event.getEntity().getPersistentData().put(
                    "epicfight_skill_tree",
                    event.getOriginal().getPersistentData().getCompound("epicfight_skill_tree").copy()
            );
        }
    }

    @SubscribeEvent
    public static void onLevelChange(PlayerXpEvent.LevelChange event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            int newLevel = serverPlayer.experienceLevel + event.getLevels();
            int lastLevel = PlayerSkillTreeData.getLastTrackedLevel(serverPlayer);
            if (newLevel > lastLevel) {
                PlayerSkillTreeData.addSkillPoints(serverPlayer, newLevel - lastLevel);
                PlayerSkillTreeData.setLastTrackedLevel(serverPlayer, newLevel);
                sync(serverPlayer);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer attacker) {
            double critRate = PlayerSkillTreeData.getCritRate(attacker);
            if (critRate > 0.0 && attacker.getRandom().nextDouble() < critRate) {
                double critMultiplier = 1.5 + PlayerSkillTreeData.getCritDamageBonus(attacker);
                event.setAmount((float) (event.getAmount() * critMultiplier));
            }
        }
    }

    public static void sync(ServerPlayer serverPlayer) {
        EpicFightNetworkManager.sendToPlayer(
                new SPSkinToneSync(
                        serverPlayer.getUUID(),
                        PlayerCharacterData.getSkinTone(serverPlayer).getId(),
                        PlayerCharacterData.getFaceStyle(serverPlayer).getId(),
                        PlayerCharacterData.getEyeColor(serverPlayer).getId(),
                        PlayerCharacterData.getHairStyle(serverPlayer).getId(),
                        PlayerCharacterData.getHairColor(serverPlayer).getId(),
                        PlayerCharacterData.getFacialHairStyle(serverPlayer).getId(),
                        PlayerCharacterData.getHeight(serverPlayer).getId(),
                        PlayerCharacterData.isCustomized(serverPlayer)
                ),
                serverPlayer
        );
        EpicFightNetworkManager.sendToPlayer(
                new SPSkillTreeSync(
                        PlayerSkillTreeData.getSkillPoints(serverPlayer),
                        new ArrayList<>(PlayerSkillTreeData.getAllocatedNodes(serverPlayer))
                ),
                serverPlayer
        );
    }
}
