package yesman.epicfight.client.gui.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import yesman.epicfight.client.gui.RpgGuiTheme;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPEquipActiveSkill;
import yesman.epicfight.network.client.CPUnlockActiveSkill;
import yesman.epicfight.world.activeskill.ActiveSkillCatalog;
import yesman.epicfight.world.activeskill.PlayerActiveSkillData;

import java.util.List;
import java.util.Optional;

/**
 * Unified Tier-ordered Active Skill screen (Common -> Rare -> Epic -> Legendary)
 * with smooth scrolling, unequal unlock point costs (1 / 2 / 3 / 4 pts),
 * varied Mana & Cooldown values, and Q/E/R/T/G hotbar binding.
 */
public class ActiveSkillScreen extends Screen {
    private static final int CARD_W = 368;
    private static final int CARD_H = 240;
    private static final int CLOSE_SIZE = 12;

    private static final int COLS = 5;
    private static final int CELL_W = 64;
    private static final int CELL_H = 44;
    private static final int CELL_GAP = 5;
    private static final int ICON_SIZE = 22;

    private static final int GRID_TOP_OFFSET = 32;
    private static final int GRID_BOTTOM_MARGIN = 46;

    private static final int COLOR_TITLE = 0xFFF2D69A;
    private static final int COLOR_LABEL = 0xFFE6D6C2;
    private static final int COLOR_MUTED = 0xFFB09E8B;
    private static final int COLOR_GOLD = 0xFFF2C94C;
    private static final int COLOR_MANA = 0xFF4FD8FF;
    private static final int COLOR_GOOD = 0xFF8BE28B;
    private static final int COLOR_DARK_LINE = 0xFF281E1A;

    private String selectedSkillId = null;
    private float scrollY = 0.0F;
    private float maxScrollY = 0.0F;
    private int closeBtnX;
    private int closeBtnY;

    public ActiveSkillScreen() {
        super(Component.literal("Skills"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Disable 1.21.1 menu blur
    }

    private int gridStartX(int x0) {
        int gridW = COLS * CELL_W + (COLS - 1) * CELL_GAP;
        return x0 + (CARD_W - gridW) / 2;
    }

    private int gridViewTop(int y0) {
        return y0 + GRID_TOP_OFFSET;
    }

    private int gridViewBottom(int y0) {
        return y0 + CARD_H - GRID_BOTTOM_MARGIN;
    }

    private int slotStripY(int y0) {
        return y0 + CARD_H - 34;
    }

    private int slotStripX(int x0) {
        int totalW = ActiveSkillCatalog.SLOT_COUNT * 28 + (ActiveSkillCatalog.SLOT_COUNT - 1) * 6;
        return x0 + (CARD_W - totalW) / 2;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0x990A0807);

        int x0 = (this.width - CARD_W) / 2;
        int y0 = (this.height - CARD_H) / 2;

        g.fill(x0 + 3, y0 + 3, x0 + CARD_W + 3, y0 + CARD_H + 3, 0x88000000);
        RpgGuiTheme.drawPanel(g, x0, y0, CARD_W, CARD_H);

        // Header
        g.fill(x0 + 4, y0 + 4, x0 + CARD_W - 4, y0 + 23, 0x44000000);
        g.fill(x0 + 4, y0 + 23, x0 + CARD_W - 4, y0 + 24, COLOR_DARK_LINE);
        g.drawString(this.font, "ACTIVE SKILLS", x0 + 10, y0 + 9, COLOR_TITLE, true);

        int pts = PlayerActiveSkillData.getClientPoints();
        int mana = Math.round(PlayerActiveSkillData.getClientMana());
        int maxMana = Math.round(PlayerActiveSkillData.getClientMaxMana());
        String info = "Skill Pts: " + pts + "   |   Mana: " + mana + "/" + maxMana + "   |   Scroll: Tier List";
        drawScaledLeft(g, info, x0 + 100, y0 + 10, pts > 0 ? COLOR_GOOD : COLOR_MANA, 0.72F);

        this.closeBtnX = x0 + CARD_W - CLOSE_SIZE - 6;
        this.closeBtnY = y0 + 5;
        RpgGuiTheme.drawCloseIcon(g, this.closeBtnX, this.closeBtnY, CLOSE_SIZE, inside(mouseX, mouseY, this.closeBtnX, this.closeBtnY, CLOSE_SIZE, CLOSE_SIZE));

        // Scrollable Tier-Ordered Grid
        List<ActiveSkillCatalog.Entry> list = ActiveSkillCatalog.allOrdered();
        int viewTop = gridViewTop(y0);
        int viewBottom = gridViewBottom(y0);
        int viewH = viewBottom - viewTop;
        int gx = gridStartX(x0);

        int cursorY = viewTop;
        ActiveSkillCatalog.Tier lastTier = null;
        int col = 0;
        ActiveSkillCatalog.Entry hoveredEntry = null;

        g.enableScissor(x0 + 6, viewTop, x0 + CARD_W - 6, viewBottom);

        for (int i = 0; i < list.size(); i++) {
            ActiveSkillCatalog.Entry entry = list.get(i);
            if (entry.tier() != lastTier) {
                if (col > 0) {
                    cursorY += CELL_H + CELL_GAP;
                    col = 0;
                }
                lastTier = entry.tier();
                int headerY = cursorY - Math.round(this.scrollY);
                if (headerY + 14 >= viewTop && headerY <= viewBottom) {
                    g.fill(gx, headerY + 9, gx + COLS * CELL_W + (COLS - 1) * CELL_GAP, headerY + 10, (entry.tier().getColor() & 0x00FFFFFF) | 0x66000000);
                    String tierHeader = entry.tier().getDisplayName().toUpperCase() + "  (" + entry.pointCost() + (entry.pointCost() == 1 ? " pt)" : " pts)");
                    drawScaledLeft(g, tierHeader, gx + 2, headerY + 1, entry.tier().getColor(), 0.68F);
                }
                cursorY += 13;
            }

            int cx = gx + col * (CELL_W + CELL_GAP);
            int cy = cursorY - Math.round(this.scrollY);

            if (cy + CELL_H >= viewTop && cy <= viewBottom) {
                boolean hovered = mouseY >= viewTop && mouseY <= viewBottom && inside(mouseX, mouseY, cx, cy, CELL_W, CELL_H);
                if (hovered) hoveredEntry = entry;

                boolean unlocked = PlayerActiveSkillData.isClientUnlocked(entry.id());
                boolean selected = entry.id().equals(this.selectedSkillId);
                boolean canAfford = pts >= entry.pointCost();
                int eqSlot = PlayerActiveSkillData.findClientEquippedSlot(entry.id());

                RpgGuiTheme.drawSlot(g, cx, cy, CELL_W, CELL_H);
                int tierColor = entry.tier().getColor();
                if (selected) {
                    g.fill(cx + 1, cy + 1, cx + CELL_W - 1, cy + CELL_H - 1, 0x2DF2C94C);
                    g.renderOutline(cx, cy, CELL_W, CELL_H, COLOR_GOLD);
                } else if (hovered) {
                    g.renderOutline(cx, cy, CELL_W, CELL_H, unlocked ? 0xFFFFFFFF : (canAfford ? COLOR_GOOD : 0xFF886666));
                } else {
                    g.renderOutline(cx, cy, CELL_W, CELL_H, unlocked ? tierColor : ((tierColor & 0x00FFFFFF) | 0x55000000));
                }

                // Icon
                int ix = cx + (CELL_W - ICON_SIZE) / 2;
                int iy = cy + 3;
                RenderSystem.enableBlend();
                if (!unlocked) {
                    RenderSystem.setShaderColor(0.45F, 0.45F, 0.48F, 0.72F);
                }
                g.blit(entry.icon(), ix, iy, 0.0F, 0.0F, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                RenderSystem.disableBlend();

                // Top-left badge: equipped key OR unlock point cost
                if (eqSlot >= 0) {
                    drawScaledLeft(g, ActiveSkillCatalog.SLOT_KEYS[eqSlot], cx + 3, cy + 2, COLOR_GOLD, 0.62F);
                } else if (!unlocked) {
                    drawScaledLeft(g, entry.pointCost() + "pt", cx + 3, cy + 2, canAfford ? COLOR_GOOD : COLOR_MUTED, 0.56F);
                }

                // Multi-hit badge top-right
                if (entry.chain().size() > 1) {
                    drawScaledLeft(g, entry.chain().size() + "x", cx + CELL_W - 11, cy + 2, tierColor, 0.54F);
                }

                String label = entry.displayName();
                if (label.length() > 13) label = label.substring(0, 12) + "…";
                drawScaledCentered(g, label, cx + CELL_W / 2, cy + 28, unlocked ? COLOR_LABEL : COLOR_MUTED, 0.54F);

                String cdStr = (entry.cooldownTicks() % 20 == 0) ? (entry.cooldownTicks() / 20) + "s" : String.format("%.1fs", entry.cooldownSeconds());
                drawScaledCentered(g, entry.manaCost() + "M • " + cdStr, cx + CELL_W / 2, cy + 36, COLOR_MANA, 0.50F);
            }

            col++;
            if (col >= COLS) {
                col = 0;
                cursorY += CELL_H + CELL_GAP;
            }
        }
        if (col > 0) {
            cursorY += CELL_H + CELL_GAP;
        }
        g.disableScissor();

        int contentH = cursorY - viewTop;
        this.maxScrollY = Math.max(0.0F, contentH - viewH);
        this.scrollY = Mth.clamp(this.scrollY, 0.0F, this.maxScrollY);

        // Subtle scrollbar indicator on right edge
        if (this.maxScrollY > 0.0F) {
            int barX = x0 + CARD_W - 8;
            g.fill(barX, viewTop, barX + 3, viewBottom, 0x44000000);
            int thumbH = Math.max(16, Math.round(viewH * (viewH / (float) contentH)));
            int thumbY = viewTop + Math.round((viewH - thumbH) * (this.scrollY / this.maxScrollY));
            g.fill(barX, thumbY, barX + 3, thumbY + thumbH, 0xCCBFAA90);
        }

        // Bottom Hotbar Binding Strip (Q, E, R, T, G)
        int stripY = slotStripY(y0);
        int stripX = slotStripX(x0);
        g.fill(x0 + 10, stripY - 12, x0 + CARD_W - 10, stripY - 11, COLOR_DARK_LINE);
        String hint = (this.selectedSkillId != null)
                ? "Click a slot or press Q/E/R/T/G to equip: " + ActiveSkillCatalog.get(this.selectedSkillId).displayName()
                : "Click locked skill to unlock  •  Click unlocked skill to bind Q/E/R/T/G  •  RMB slot: Clear";
        drawScaledCentered(g, hint, x0 + CARD_W / 2, stripY - 9, this.selectedSkillId != null ? COLOR_GOLD : COLOR_MUTED, 0.58F);

        for (int s = 0; s < ActiveSkillCatalog.SLOT_COUNT; s++) {
            int sx = stripX + s * 34;
            boolean hov = inside(mouseX, mouseY, sx, stripY, 28, 28);
            RpgGuiTheme.drawSlot(g, sx, stripY, 28, 28);
            if (this.selectedSkillId != null) {
                g.renderOutline(sx, stripY, 28, 28, hov ? COLOR_GOLD : 0x88F2C94C);
            } else if (hov) {
                g.renderOutline(sx, stripY, 28, 28, 0x88FFFFFF);
            }
            ActiveSkillCatalog.Entry bound = ActiveSkillCatalog.get(PlayerActiveSkillData.getClientSlotSkill(s));
            if (bound != null) {
                RenderSystem.enableBlend();
                g.blit(bound.icon(), sx + 2, stripY + 2, 0.0F, 0.0F, 24, 24, 24, 24);
                RenderSystem.disableBlend();
            }
            drawScaledLeft(g, ActiveSkillCatalog.SLOT_KEYS[s], sx + 2, stripY + 1, COLOR_GOLD, 0.62F);
        }

        super.render(g, mouseX, mouseY, partialTick);

        if (hoveredEntry != null) {
            boolean unlocked = PlayerActiveSkillData.isClientUnlocked(hoveredEntry.id());
            boolean canAfford = pts >= hoveredEntry.pointCost();
            String cdStr = (hoveredEntry.cooldownTicks() % 20 == 0) ? (hoveredEntry.cooldownTicks() / 20) + "s" : String.format("%.1fs", hoveredEntry.cooldownSeconds());
            List<Component> tip = new java.util.ArrayList<>();
            tip.add(Component.literal(hoveredEntry.displayName() + " [" + hoveredEntry.tier().getDisplayName() + "]").withColor(hoveredEntry.tier().getColor()));
            tip.add(Component.literal("Cost: " + hoveredEntry.manaCost() + " Mana  |  CD: " + cdStr).withColor(COLOR_MANA));
            if (hoveredEntry.chain().size() > 1) {
                tip.add(Component.literal("Full " + hoveredEntry.chain().size() + "-hit combo chain").withColor(COLOR_TITLE));
            }
            tip.add(Component.literal(unlocked
                    ? "Unlocked — Click to select & bind to Q/E/R/T/G"
                    : "Locked — Requires " + hoveredEntry.pointCost() + (hoveredEntry.pointCost() == 1 ? " Skill Point" : " Skill Points"))
                    .withColor(unlocked ? COLOR_GOOD : (canAfford ? COLOR_GOOD : 0xFFFF7777)));
            g.renderTooltip(this.font, tip, Optional.empty(), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.scrollY = Mth.clamp(this.scrollY - (float) scrollY * 22.0F, 0.0F, this.maxScrollY);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x0 = (this.width - CARD_W) / 2;
        int y0 = (this.height - CARD_H) / 2;

        if (button == 0 && inside(mouseX, mouseY, this.closeBtnX, this.closeBtnY, CLOSE_SIZE, CLOSE_SIZE)) {
            playClick(1.0F);
            this.onClose();
            return true;
        }

        // Bottom hotbar strip clicks
        int stripY = slotStripY(y0);
        int stripX = slotStripX(x0);
        for (int s = 0; s < ActiveSkillCatalog.SLOT_COUNT; s++) {
            int sx = stripX + s * 34;
            if (inside(mouseX, mouseY, sx, stripY, 28, 28)) {
                if (button == 1) {
                    EpicFightNetworkManager.sendToServer(new CPEquipActiveSkill(s, ""));
                    playClick(0.8F);
                    return true;
                }
                if (button == 0 && this.selectedSkillId != null) {
                    EpicFightNetworkManager.sendToServer(new CPEquipActiveSkill(s, this.selectedSkillId));
                    this.selectedSkillId = null;
                    playClick(1.1F);
                    return true;
                }
            }
        }

        // Tier-ordered scrollable grid clicks
        int viewTop = gridViewTop(y0);
        int viewBottom = gridViewBottom(y0);
        if (button == 0 && mouseY >= viewTop && mouseY <= viewBottom) {
            List<ActiveSkillCatalog.Entry> list = ActiveSkillCatalog.allOrdered();
            int gx = gridStartX(x0);
            int cursorY = viewTop;
            ActiveSkillCatalog.Tier lastTier = null;
            int col = 0;
            int pts = PlayerActiveSkillData.getClientPoints();

            for (ActiveSkillCatalog.Entry entry : list) {
                if (entry.tier() != lastTier) {
                    if (col > 0) {
                        cursorY += CELL_H + CELL_GAP;
                        col = 0;
                    }
                    lastTier = entry.tier();
                    cursorY += 13;
                }
                int cx = gx + col * (CELL_W + CELL_GAP);
                int cy = cursorY - Math.round(this.scrollY);
                if (inside(mouseX, mouseY, cx, cy, CELL_W, CELL_H)) {
                    if (PlayerActiveSkillData.isClientUnlocked(entry.id())) {
                        this.selectedSkillId = entry.id();
                        playClick(1.05F);
                    } else if (pts >= entry.pointCost()) {
                        EpicFightNetworkManager.sendToServer(new CPUnlockActiveSkill(entry.id()));
                        this.selectedSkillId = entry.id();
                        playClick(1.25F);
                    } else {
                        playClick(0.65F);
                    }
                    return true;
                }
                col++;
                if (col >= COLS) {
                    col = 0;
                    cursorY += CELL_H + CELL_GAP;
                }
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.selectedSkillId != null) {
            int slot = switch (keyCode) {
                case GLFW.GLFW_KEY_Q -> 0;
                case GLFW.GLFW_KEY_E -> 1;
                case GLFW.GLFW_KEY_R -> 2;
                case GLFW.GLFW_KEY_T -> 3;
                case GLFW.GLFW_KEY_G -> 4;
                default -> -1;
            };
            if (slot >= 0) {
                EpicFightNetworkManager.sendToServer(new CPEquipActiveSkill(slot, this.selectedSkillId));
                this.selectedSkillId = null;
                playClick(1.1F);
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private static void playClick(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.55F));
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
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
