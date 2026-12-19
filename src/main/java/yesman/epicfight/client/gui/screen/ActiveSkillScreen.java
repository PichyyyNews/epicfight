package yesman.epicfight.client.gui.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;
import yesman.epicfight.client.gui.RpgGuiTheme;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPEquipActiveSkill;
import yesman.epicfight.network.client.CPUnlockActiveSkill;
import yesman.epicfight.world.activeskill.ActiveSkillCatalog;
import yesman.epicfight.world.activeskill.PlayerActiveSkillData;

import java.util.List;

/**
 * Active Skill screen opened from the {@code Skill} card in {@link GameMenuScreen}.
 * Players unlock skills with Active Skill Points (1 free + 1 every 4 levels)
 * and bind unlocked skills directly to hotbar slots Q / E / R / T / G.
 */
public class ActiveSkillScreen extends Screen {
    private static final int CARD_W = 356;
    private static final int CARD_H = 236;
    private static final int CLOSE_SIZE = 12;

    private static final int COLS = 5;
    private static final int CELL_W = 62;
    private static final int CELL_H = 44;
    private static final int CELL_GAP = 5;
    private static final int ICON_SIZE = 24;

    private static final int COLOR_TITLE = 0xFFF2D69A;
    private static final int COLOR_LABEL = 0xFFE6D6C2;
    private static final int COLOR_MUTED = 0xFFB09E8B;
    private static final int COLOR_GOLD = 0xFFF2C94C;
    private static final int COLOR_MANA = 0xFF4FD8FF;
    private static final int COLOR_GOOD = 0xFF8BE28B;
    private static final int COLOR_DARK_LINE = 0xFF281E1A;

    private ActiveSkillCatalog.Category activeTab = ActiveSkillCatalog.Category.INNATE;
    private String selectedSkillId = null;
    private int closeBtnX;
    private int closeBtnY;
    private final Button[] tabButtons = new Button[3];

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

    @Override
    protected void init() {
        super.init();
        int x0 = (this.width - CARD_W) / 2;
        int y0 = (this.height - CARD_H) / 2;

        ActiveSkillCatalog.Category[] cats = ActiveSkillCatalog.Category.values();
        int tabW = 74;
        int tabGap = 6;
        int totalTabW = cats.length * tabW + (cats.length - 1) * tabGap;
        int tabStartX = x0 + (CARD_W - totalTabW) / 2;
        int tabY = y0 + 28;
        for (int i = 0; i < cats.length; i++) {
            final ActiveSkillCatalog.Category cat = cats[i];
            int count = ActiveSkillCatalog.byCategory(cat).size();
            Button btn = this.addRenderableWidget(
                    Button.builder(Component.literal(cat.getDisplayName() + " (" + count + ")"), b -> {
                                this.activeTab = cat;
                                updateTabStates();
                            })
                            .bounds(tabStartX + i * (tabW + tabGap), tabY, tabW, 18)
                            .build()
            );
            this.tabButtons[i] = btn;
        }
        updateTabStates();
    }

    private void updateTabStates() {
        ActiveSkillCatalog.Category[] cats = ActiveSkillCatalog.Category.values();
        for (int i = 0; i < cats.length; i++) {
            if (this.tabButtons[i] != null) {
                this.tabButtons[i].active = (cats[i] != this.activeTab);
            }
        }
    }

    private int gridStartX(int x0) {
        int gridW = COLS * CELL_W + (COLS - 1) * CELL_GAP;
        return x0 + (CARD_W - gridW) / 2;
    }

    private int gridStartY(int y0) {
        return y0 + 52;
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
        String info = "Skill Pts: " + pts + "   |   Mana: " + mana + "/" + maxMana;
        drawScaledLeft(g, info, x0 + 108, y0 + 10, pts > 0 ? COLOR_GOOD : COLOR_MANA, 0.78F);

        this.closeBtnX = x0 + CARD_W - CLOSE_SIZE - 6;
        this.closeBtnY = y0 + 5;
        RpgGuiTheme.drawCloseIcon(g, this.closeBtnX, this.closeBtnY, CLOSE_SIZE, inside(mouseX, mouseY, this.closeBtnX, this.closeBtnY, CLOSE_SIZE, CLOSE_SIZE));

        // Skill Grid
        List<ActiveSkillCatalog.Entry> list = ActiveSkillCatalog.byCategory(this.activeTab);
        int gx = gridStartX(x0);
        int gy = gridStartY(y0);
        ActiveSkillCatalog.Entry hoveredEntry = null;

        for (int i = 0; i < list.size(); i++) {
            ActiveSkillCatalog.Entry entry = list.get(i);
            int col = i % COLS;
            int row = i / COLS;
            int cx = gx + col * (CELL_W + CELL_GAP);
            int cy = gy + row * (CELL_H + CELL_GAP);
            boolean hovered = inside(mouseX, mouseY, cx, cy, CELL_W, CELL_H);
            if (hovered) hoveredEntry = entry;

            boolean unlocked = PlayerActiveSkillData.isClientUnlocked(entry.id());
            boolean selected = entry.id().equals(this.selectedSkillId);
            int eqSlot = PlayerActiveSkillData.findClientEquippedSlot(entry.id());

            RpgGuiTheme.drawSlot(g, cx, cy, CELL_W, CELL_H);
            if (selected) {
                g.fill(cx + 1, cy + 1, cx + CELL_W - 1, cy + CELL_H - 1, 0x2DF2C94C);
                g.renderOutline(cx, cy, CELL_W, CELL_H, COLOR_GOLD);
            } else if (hovered) {
                g.renderOutline(cx, cy, CELL_W, CELL_H, unlocked ? 0xFFFFFFFF : (pts > 0 ? COLOR_GOOD : 0xFF886666));
            } else if (eqSlot >= 0) {
                g.renderOutline(cx, cy, CELL_W, CELL_H, 0xAA4FD8FF);
            }

            // Icon
            int ix = cx + (CELL_W - ICON_SIZE) / 2;
            int iy = cy + 3;
            RenderSystem.enableBlend();
            if (!unlocked) {
                RenderSystem.setShaderColor(0.45F, 0.45F, 0.48F, 0.72F);
            } else {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
            g.blit(entry.icon(), ix, iy, 0.0F, 0.0F, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();

            // Corner badge: equipped key OR lock tag
            if (eqSlot >= 0) {
                drawScaledLeft(g, ActiveSkillCatalog.SLOT_KEYS[eqSlot], cx + 3, cy + 2, COLOR_GOLD, 0.62F);
            } else if (!unlocked) {
                drawScaledLeft(g, "1pt", cx + 3, cy + 2, pts > 0 ? COLOR_GOOD : COLOR_MUTED, 0.56F);
            }

            // Short Name
            String label = entry.displayName();
            if (label.length() > 13) label = label.substring(0, 12) + "…";
            drawScaledCentered(g, label, cx + CELL_W / 2, cy + 29, unlocked ? COLOR_LABEL : COLOR_MUTED, 0.54F);

            // Mana & CD line
            String meta = entry.manaCost() + "M • " + Math.round(entry.cooldownSeconds()) + "s";
            drawScaledCentered(g, meta, cx + CELL_W / 2, cy + 37, COLOR_MANA, 0.50F);
        }

        // Bottom Hotbar Binding Strip (Q, E, R, T, G)
        int stripY = slotStripY(y0);
        int stripX = slotStripX(x0);
        g.fill(x0 + 10, stripY - 12, x0 + CARD_W - 10, stripY - 11, COLOR_DARK_LINE);
        String hint = (this.selectedSkillId != null)
                ? "Click a slot or press Q/E/R/T/G to equip: " + ActiveSkillCatalog.get(this.selectedSkillId).displayName()
                : (pts > 0 ? "Click a locked skill to unlock (1 pt)  •  Click unlocked skill to equip" : "Click an unlocked skill, then assign to Q / E / R / T / G");
        drawScaledCentered(g, hint, x0 + CARD_W / 2, stripY - 9, this.selectedSkillId != null ? COLOR_GOLD : COLOR_MUTED, 0.62F);

        for (int s = 0; s < ActiveSkillCatalog.SLOT_COUNT; s++) {
            int sx = stripX + s * 34;
            boolean hov = inside(mouseX, mouseY, sx, stripY, 28, 28);
            RpgGuiTheme.drawSlot(g, sx, stripY, 28, 28);
            if (this.selectedSkillId != null) {
                g.renderOutline(sx, stripY, 28, 28, hov ? COLOR_GOLD : 0x88F2C94C);
            } else if (hov) {
                g.renderOutline(sx, stripY, 28, 28, 0x88FFFFFF);
            }
            String boundId = PlayerActiveSkillData.getClientSlotSkill(s);
            ActiveSkillCatalog.Entry bound = ActiveSkillCatalog.get(boundId);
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
            g.renderTooltip(this.font,
                    List.of(
                            Component.literal(hoveredEntry.displayName()).withColor(COLOR_TITLE),
                            Component.literal("Cost: " + hoveredEntry.manaCost() + " Mana  |  CD: " + Math.round(hoveredEntry.cooldownSeconds()) + "s").withColor(COLOR_MANA),
                            Component.literal(unlocked ? "Unlocked — Click to select & bind to Q/E/R/T/G" : "Locked — Click to unlock (1 Skill Point)").withColor(unlocked ? COLOR_GOOD : COLOR_MUTED)
                    ),
                    java.util.Optional.empty(),
                    mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        int x0 = (this.width - CARD_W) / 2;
        int y0 = (this.height - CARD_H) / 2;

        if (button == 0 && inside(mouseX, mouseY, this.closeBtnX, this.closeBtnY, CLOSE_SIZE, CLOSE_SIZE)) {
            playClick(1.0F);
            this.onClose();
            return true;
        }

        // Bottom hotbar strip clicks (equip selected OR right-click to clear slot)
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

        // Skill grid clicks
        if (button == 0) {
            List<ActiveSkillCatalog.Entry> list = ActiveSkillCatalog.byCategory(this.activeTab);
            int gx = gridStartX(x0);
            int gy = gridStartY(y0);
            for (int i = 0; i < list.size(); i++) {
                ActiveSkillCatalog.Entry entry = list.get(i);
                int col = i % COLS;
                int row = i / COLS;
                int cx = gx + col * (CELL_W + CELL_GAP);
                int cy = gy + row * (CELL_H + CELL_GAP);
                if (inside(mouseX, mouseY, cx, cy, CELL_W, CELL_H)) {
                    if (PlayerActiveSkillData.isClientUnlocked(entry.id())) {
                        this.selectedSkillId = entry.id();
                        playClick(1.05F);
                    } else if (PlayerActiveSkillData.getClientPoints() > 0) {
                        EpicFightNetworkManager.sendToServer(new CPUnlockActiveSkill(entry.id()));
                        this.selectedSkillId = entry.id();
                        playClick(1.25F);
                    } else {
                        playClick(0.65F);
                    }
                    return true;
                }
            }
        }

        return false;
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
