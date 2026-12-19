package yesman.epicfight.client.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.client.gui.RpgGuiTheme;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPUseQuickSlot;
import yesman.epicfight.world.inventory.MmoInventoryMenu;
import yesman.epicfight.world.item.AppearanceTicketItem;
import yesman.epicfight.world.item.PassiveResetScrollItem;

/**
 * PoE2-inspired MMORPG Equipment & Inventory screen.
 * Uses {@link RpgGuiTheme} sliced panels and slots to match the user's resource pack seamlessly.
 */
public class MmoInventoryScreen extends AbstractContainerScreen<MmoInventoryMenu> {
    private static final int CLOSE_SIZE = 18;
    private static final int COLOR_TITLE = 0xFFF2D69A;
    private static final int COLOR_LABEL = 0xFFD9C7B4;
    private static final int COLOR_MUTED = 0xFFB09E8B;
    private static final int COLOR_GOLD = 0xFFF2C94C;
    private static final int COLOR_DARK_LINE = 0xFF281E1A;

    private int closeBtnX;
    private int closeBtnY;

    public MmoInventoryScreen(MmoInventoryMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, Component.literal("Inventory"));
        this.imageWidth = 176;
        this.imageHeight = 204;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Disable Minecraft 1.21.1 menu blur so panels and item icons stay crisp
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        // Soft dim behind window
        g.fill(0, 0, this.width, this.height, 0x880A0807);

        int x0 = this.leftPos;
        int y0 = this.topPos;

        // Drop shadow + main RPG panel
        g.fill(x0 + 3, y0 + 3, x0 + this.imageWidth + 3, y0 + this.imageHeight + 3, 0x88000000);
        RpgGuiTheme.drawPanel(g, x0, y0, this.imageWidth, this.imageHeight);

        // Header bar
        g.fill(x0 + 4, y0 + 4, x0 + this.imageWidth - 4, y0 + 19, 0x44000000);
        g.fill(x0 + 4, y0 + 19, x0 + this.imageWidth - 4, y0 + 20, COLOR_DARK_LINE);
        drawScaledLeft(g, "INVENTORY", x0 + 10, y0 + 8, COLOR_TITLE, 0.90F);

        this.closeBtnX = x0 + this.imageWidth - CLOSE_SIZE - 4;
        this.closeBtnY = y0 + 3;
        RpgGuiTheme.drawCloseIcon(g, this.closeBtnX, this.closeBtnY, CLOSE_SIZE);

        // --- Upper Paper-Doll Equipment Area ---
        // Left: Large Main Weapon Frame (locked held hand!)
        int wepFrameX = x0 + MmoInventoryMenu.WEAPON_X - 13;
        int wepFrameY = y0 + MmoInventoryMenu.WEAPON_Y - 18;
        RpgGuiTheme.drawSlot(g, wepFrameX, wepFrameY, 42, 52);
        g.renderOutline(wepFrameX, wepFrameY, 42, 52, 0x99F2C94C);
        RpgGuiTheme.drawSlot(g, x0 + MmoInventoryMenu.WEAPON_X - 1, y0 + MmoInventoryMenu.WEAPON_Y - 1, 18, 18);
        drawScaledCentered(g, "WEAPON", wepFrameX + 21, wepFrameY + 4, COLOR_GOLD, 0.65F);
        drawScaledCentered(g, "MAIN HAND", wepFrameX + 21, wepFrameY + 42, COLOR_MUTED, 0.56F);

        // Right: Large Off-Hand Frame
        int offFrameX = x0 + MmoInventoryMenu.OFFHAND_X - 13;
        int offFrameY = y0 + MmoInventoryMenu.OFFHAND_Y - 18;
        RpgGuiTheme.drawSlot(g, offFrameX, offFrameY, 42, 52);
        RpgGuiTheme.drawSlot(g, x0 + MmoInventoryMenu.OFFHAND_X - 1, y0 + MmoInventoryMenu.OFFHAND_Y - 1, 18, 18);
        drawScaledCentered(g, "OFF-HAND", offFrameX + 21, offFrameY + 4, COLOR_LABEL, 0.62F);
        drawScaledCentered(g, "SHIELD", offFrameX + 21, offFrameY + 42, COLOR_MUTED, 0.56F);

        // Center: Armor vertical stack (Helmet, Chest, Legs, Boots)
        String[] armorLabels = { "H", "C", "L", "B" };
        for (int i = 0; i < 4; i++) {
            int ax = x0 + MmoInventoryMenu.ARMOR_X - 1;
            int ay = y0 + MmoInventoryMenu.ARMOR_Y + i * 20 - 1;
            RpgGuiTheme.drawSlot(g, ax, ay, 18, 18);
            if (!this.menu.slots.get(MmoInventoryMenu.IDX_HELMET + i).hasItem()) {
                drawScaledCentered(g, armorLabels[i], ax + 9, ay + 6, 0x55D9C7B4, 0.72F);
            }
        }

        // Quick Flask / Consumable 3-slot bar (bound to keys 1, 2, 3)
        drawScaledCentered(g, "QUICK SLOTS (1-3)", x0 + this.imageWidth / 2, y0 + MmoInventoryMenu.QUICK_Y - 9, COLOR_LABEL, 0.65F);
        for (int i = 0; i < 3; i++) {
            int qx = x0 + MmoInventoryMenu.QUICK_X + i * 20 - 1;
            int qy = y0 + MmoInventoryMenu.QUICK_Y - 1;
            RpgGuiTheme.drawSlot(g, qx, qy, 18, 18);
            drawScaledLeft(g, String.valueOf(i + 1), qx + 2, qy + 1, 0xCCF2D69A, 0.58F);
        }

        // Divider between Equipment and Backpack
        g.fill(x0 + 8, y0 + 133, x0 + this.imageWidth - 8, y0 + 134, COLOR_DARK_LINE);
        drawScaledLeft(g, "BAG", x0 + 9, y0 + 135, COLOR_MUTED, 0.62F);

        // Lower 9x3 Backpack Grid (27 slots)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                RpgGuiTheme.drawSlot(g,
                        x0 + MmoInventoryMenu.BAG_X + col * 18 - 1,
                        y0 + MmoInventoryMenu.BAG_Y + row * 18 - 1,
                        18, 18);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // Labels are drawn cleanly inside renderBg
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0
                && mouseX >= this.closeBtnX && mouseX <= this.closeBtnX + CLOSE_SIZE
                && mouseY >= this.closeBtnY && mouseY <= this.closeBtnY + CLOSE_SIZE) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.6F));
            this.onClose();
            return true;
        }

        // Allow right-clicking scrolls/consumables directly in the bag or quick slots when cursor is empty!
        if (button == 1 && this.menu.getCarried().isEmpty()) {
            Slot hovered = this.getSlotUnderMouse();
            if (hovered != null && hovered.hasItem()) {
                ItemStack stack = hovered.getItem();
                if (stack.getItem() instanceof AppearanceTicketItem) {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new CharacterCreationScreen());
                    }
                    return true;
                }
                if (stack.getItem() instanceof PassiveResetScrollItem) {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new PassiveResetConfirmScreen());
                    }
                    return true;
                }
                if (isQuickConsumable(stack)) {
                    EpicFightNetworkManager.sendToServer(new CPUseQuickSlot(hovered.getContainerSlot()));
                    return true;
                }
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static boolean isQuickConsumable(ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.PotionItem
                || stack.has(net.minecraft.core.component.DataComponents.FOOD);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (EpicFightKeyMappings.OPEN_STATUS.matches(keyCode, scanCode)) {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new PlayerStatusScreen());
            }
            return true;
        }
        if (EpicFightKeyMappings.OPEN_SKILL_TREE.matches(keyCode, scanCode)) {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new PassiveSkillTreeScreen());
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void drawScaledCentered(GuiGraphics g, String text, int cx, int y, int color, float scale) {
        g.pose().pushPose();
        g.pose().translate(cx, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(this.font, text, -this.font.width(text) / 2, 0, color, true);
        g.pose().popPose();
    }

    private void drawScaledLeft(GuiGraphics g, String text, int x, int y, int color, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(this.font, text, 0, 0, color, true);
        g.pose().popPose();
    }
}
