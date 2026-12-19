package yesman.epicfight.client.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPResetSkillTree;
import yesman.epicfight.world.skilltree.PassiveSkillTree;
import yesman.epicfight.world.skilltree.PlayerSkillTreeData;

import java.util.Set;

/**
 * Confirmation modal opened when right-clicking a Passive Reset Scroll.
 */
public class PassiveResetConfirmScreen extends Screen {
    private static final ResourceLocation SCROLL_ICON = EpicFightMod.identifier("textures/item/passive_reset_scroll.png");
    private static final int CARD_W = 248;
    private static final int CARD_H = 148;

    private int confirmX, confirmY, confirmW = 96, confirmH = 22;
    private int cancelX, cancelY, cancelW = 96, cancelH = 22;

    public PassiveResetConfirmScreen() {
        super(Component.literal("Reset Passive Skill Tree"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Disable Minecraft 1.21.1 full-screen menu blur so the modal stays crisp
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0xAA05070C);

        int cx = this.width / 2;
        int cy = this.height / 2;
        int x0 = cx - CARD_W / 2;
        int y0 = cy - CARD_H / 2;

        Set<String> allocated = PlayerSkillTreeData.getClientAllocatedNodes();
        int refund = 0;
        for (String id : allocated) {
            if (!PassiveSkillTree.START_NODE_ID.equals(id) && PassiveSkillTree.getNode(id) != null) {
                refund++;
            }
        }
        boolean isCreative = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();

        // Card drop shadow + obsidian body + cyan-gold RPG frame
        g.fill(x0 + 3, y0 + 3, x0 + CARD_W + 3, y0 + CARD_H + 3, 0x99000000);
        g.fill(x0, y0, x0 + CARD_W, y0 + CARD_H, 0xF50E1118);
        g.fillGradient(x0 + 1, y0 + 1, x0 + CARD_W - 1, y0 + 44, 0x3338BDF8, 0x00000000);
        g.renderOutline(x0 - 1, y0 - 1, CARD_W + 2, CARD_H + 2, 0xFF06070B);
        g.renderOutline(x0, y0, CARD_W, CARD_H, 0xFF38BDF8);
        // Corner gold rivets
        g.fill(x0, y0, x0 + 4, y0 + 4, 0xFFE6C200);
        g.fill(x0 + CARD_W - 4, y0, x0 + CARD_W, y0 + 4, 0xFFE6C200);
        g.fill(x0, y0 + CARD_H - 4, x0 + 4, y0 + CARD_H, 0xFFE6C200);
        g.fill(x0 + CARD_W - 4, y0 + CARD_H - 4, x0 + CARD_W, y0 + CARD_H, 0xFFE6C200);

        // Scroll icon
        g.blit(SCROLL_ICON, cx - 18, y0 + 10, 0.0F, 0.0F, 36, 36, 36, 36);

        g.drawCenteredString(this.font, "RESET PASSIVE SKILL TREE", cx, y0 + 52, 0xFFE6C200);
        if (refund > 0) {
            g.drawCenteredString(this.font, "Refunds " + refund + " Skill Point" + (refund == 1 ? "" : "s"), cx, y0 + 70, 0xFF4ADE80);
            String costLine = isCreative ? "Cost: Free (Creative Mode)" : "Consumes 1 Passive Reset Scroll";
            g.drawCenteredString(this.font, costLine, cx, y0 + 84, 0xFFA8B5CE);
        } else {
            g.drawCenteredString(this.font, "No passive nodes are allocated.", cx, y0 + 72, 0xFFFFB703);
            g.drawCenteredString(this.font, "Scroll will NOT be consumed.", cx, y0 + 86, 0xFF9AA4B8);
        }

        // Buttons
        this.confirmX = cx - this.confirmW - 8;
        this.confirmY = y0 + CARD_H - 34;
        this.cancelX = cx + 8;
        this.cancelY = y0 + CARD_H - 34;

        boolean canConfirm = refund > 0;
        boolean hovConfirm = canConfirm && isInside(mouseX, mouseY, this.confirmX, this.confirmY, this.confirmW, this.confirmH);
        boolean hovCancel = isInside(mouseX, mouseY, this.cancelX, this.cancelY, this.cancelW, this.cancelH);

        int confirmBg = !canConfirm ? 0xFF1F242E : (hovConfirm ? 0xFF145369 : 0xFF0E394A);
        int confirmBorder = !canConfirm ? 0xFF3E4658 : (hovConfirm ? 0xFFFFFFFF : 0xFF38BDF8);
        g.fill(this.confirmX, this.confirmY, this.confirmX + this.confirmW, this.confirmY + this.confirmH, confirmBg);
        g.renderOutline(this.confirmX, this.confirmY, this.confirmW, this.confirmH, confirmBorder);
        g.drawCenteredString(this.font, "CONFIRM RESET", this.confirmX + this.confirmW / 2, this.confirmY + 7, canConfirm ? 0xFFFFFFFF : 0xFF6B7280);

        int cancelBg = hovCancel ? 0xFF3A2424 : 0xFF1E1818;
        int cancelBorder = hovCancel ? 0xFFFFFFFF : 0xFF7A4B4B;
        g.fill(this.cancelX, this.cancelY, this.cancelX + this.cancelW, this.cancelY + this.cancelH, cancelBg);
        g.renderOutline(this.cancelX, this.cancelY, this.cancelW, this.cancelH, cancelBorder);
        g.drawCenteredString(this.font, "CANCEL", this.cancelX + this.cancelW / 2, this.cancelY + 7, 0xFFE5E7EB);
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (isInside(mouseX, mouseY, this.confirmX, this.confirmY, this.confirmW, this.confirmH)) {
                Set<String> allocated = PlayerSkillTreeData.getClientAllocatedNodes();
                if (allocated.size() > 1) {
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9F, 0.85F));
                    EpicFightNetworkManager.sendToServer(CPResetSkillTree.INSTANCE);
                } else {
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.7F, 0.6F));
                }
                this.onClose();
                return true;
            }
            if (isInside(mouseX, mouseY, this.cancelX, this.cancelY, this.cancelW, this.cancelH)) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.6F));
                this.onClose();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
