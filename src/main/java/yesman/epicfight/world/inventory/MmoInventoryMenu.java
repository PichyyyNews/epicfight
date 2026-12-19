package yesman.epicfight.world.inventory;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import yesman.epicfight.registry.entries.EpicFightMenuTypes;

/**
 * PoE2-style MMORPG Equipment & Inventory container backed by the player's real Inventory.
 * <ul>
 *     <li>Slot 0 (Main Weapon — locked held hand)</li>
 *     <li>Slot 40 (Off-Hand / Shield)</li>
 *     <li>Slots 39, 38, 37, 36 (Helmet, Chest, Legs, Boots)</li>
 *     <li>Slots 1, 2, 3 (Quick Flask / Consumable slots bound to keys 1/2/3)</li>
 *     <li>Slots 9..35 (27-slot Backpack grid)</li>
 * </ul>
 */
public class MmoInventoryMenu extends AbstractContainerMenu {
    // Menu slot indices
    public static final int IDX_WEAPON = 0;
    public static final int IDX_OFFHAND = 1;
    public static final int IDX_HELMET = 2;
    public static final int IDX_CHEST = 3;
    public static final int IDX_LEGS = 4;
    public static final int IDX_BOOTS = 5;
    public static final int IDX_QUICK_START = 6;   // 6, 7, 8 -> inv slots 1, 2, 3
    public static final int IDX_QUICK_END = 9;
    public static final int IDX_BAG_START = 9;     // 9..35 -> inv slots 9..35
    public static final int IDX_BAG_END = 36;

    // Layout coordinates relative to screen (leftPos, topPos)
    public static final int WEAPON_X = 28;
    public static final int WEAPON_Y = 46;
    public static final int OFFHAND_X = 132;
    public static final int OFFHAND_Y = 46;
    public static final int ARMOR_X = 80;
    public static final int ARMOR_Y = 22;
    public static final int QUICK_X = 60;
    public static final int QUICK_Y = 112;
    public static final int BAG_X = 8;
    public static final int BAG_Y = 142;

    public MmoInventoryMenu(int containerId, Inventory playerInventory) {
        super(EpicFightMenuTypes.MMO_INVENTORY.get(), containerId);

        // 0: Main Weapon (real inventory slot 0 — locked hand!)
        this.addSlot(new Slot(playerInventory, 0, WEAPON_X, WEAPON_Y));

        // 1: Off-Hand / Shield (real inventory slot 40)
        this.addSlot(new Slot(playerInventory, 40, OFFHAND_X, OFFHAND_Y));

        // 2..5: Armor slots (Helmet 39, Chest 38, Legs 37, Boots 36)
        EquipmentSlot[] armorSlots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
        for (int i = 0; i < 4; i++) {
            final EquipmentSlot eq = armorSlots[i];
            int invIndex = 39 - i;
            this.addSlot(new Slot(playerInventory, invIndex, ARMOR_X, ARMOR_Y + i * 20) {
                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    Equipable equipable = Equipable.get(stack);
                    return equipable != null && equipable.getEquipmentSlot() == eq;
                }
            });
        }

        // 6..8: Quick Flask / Consumable slots (real inventory slots 1, 2, 3)
        for (int i = 0; i < 3; i++) {
            this.addSlot(new Slot(playerInventory, 1 + i, QUICK_X + i * 20, QUICK_Y));
        }

        // 9..35: Backpack 9x3 grid (real inventory slots 9..35)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, 9 + row * 9 + col, BAG_X + col * 18, BAG_Y + row * 18));
            }
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index < IDX_BAG_START) {
            // Equipment / Quick slot -> Backpack
            if (!this.moveItemStackTo(stack, IDX_BAG_START, IDX_BAG_END, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Backpack -> Smart equip!
            Equipable equipable = Equipable.get(stack);
            if (stack.getItem() instanceof ArmorItem && equipable != null) {
                int target = switch (equipable.getEquipmentSlot()) {
                    case HEAD -> IDX_HELMET;
                    case CHEST -> IDX_CHEST;
                    case LEGS -> IDX_LEGS;
                    case FEET -> IDX_BOOTS;
                    default -> -1;
                };
                if (target >= 0 && this.moveItemStackTo(stack, target, target + 1, false)) {
                    // Equipped into armor slot
                } else {
                    return ItemStack.EMPTY;
                }
            } else if (stack.getItem() instanceof ShieldItem) {
                if (!this.moveItemStackTo(stack, IDX_OFFHAND, IDX_OFFHAND + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.is(net.minecraft.tags.ItemTags.SWORDS)
                    || stack.is(net.minecraft.tags.ItemTags.AXES)
                    || stack.is(net.minecraft.tags.ItemTags.PICKAXES)) {
                if (!this.moveItemStackTo(stack, IDX_WEAPON, IDX_WEAPON + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // Default Shift-click tries Quick Flask slots 1/2/3
                if (!this.moveItemStackTo(stack, IDX_QUICK_START, IDX_QUICK_END, false)) {
                    return ItemStack.EMPTY;
                }
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return copy;
    }
}
