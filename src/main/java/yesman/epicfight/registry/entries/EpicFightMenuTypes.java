package yesman.epicfight.registry.entries;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.world.inventory.MmoInventoryMenu;

public final class EpicFightMenuTypes {
    private EpicFightMenuTypes() {}

    public static final DeferredRegister<MenuType<?>> REGISTRY = DeferredRegister.create(Registries.MENU, EpicFightMod.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<MmoInventoryMenu>> MMO_INVENTORY =
            REGISTRY.register("mmo_inventory", () ->
                    IMenuTypeExtension.create((containerId, playerInventory, extraData) ->
                            new MmoInventoryMenu(containerId, playerInventory)
                    )
            );
}
