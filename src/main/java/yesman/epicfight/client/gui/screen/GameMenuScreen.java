package yesman.epicfight.client.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import yesman.epicfight.client.gui.RpgGuiTheme;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPOpenMmoInventory;
import yesman.epicfight.world.skilltree.PlayerSkillTreeData;

/**
 * Unified RPG hub menu opened with {@code I} or {@code Esc} in Survival mode.
 * {@code E} is reserved for Skill Slot 2 in Survival.
 * Styled with {@link RpgGuiTheme} and vanilla Minecraft {@link Button} widgets.
 */
@EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
public class GameMenuScreen extends Screen {
    private static final int CARD_W = 204;
    private static final int CARD_H = 212;
    private static final int CLOSE_SIZE = 12;
    private static final int COLOR_TITLE = 0xFFF2D69A;
    private static final int COLOR_MUTED = 0xFFB09E8B;
    private static final int COLOR_GOOD = 0xFF8BE28B;
    private static final int COLOR_DARK_LINE = 0xFF281E1A;

    private int closeBtnX;
    private int closeBtnY;

    public GameMenuScreen() {
        super(Component.literal("Menu"));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null && EpicFightKeyMappings.OPEN_GAME_MENU.consumeClick()) {
            mc.setScreen(new GameMenuScreen());
        }
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isCreative() || player.isSpectator()) {
            return;
        }
        // Reserve E for Skill Slot 2 in Survival (do not pop open InventoryScreen)
        if (event.getNewScreen() instanceof InventoryScreen) {
            event.setCanceled(true);
            return;
        }
        // Replace Esc PauseScreen with our unified RPG Menu
        if (event.getNewScreen() instanceof PauseScreen) {
            event.setNewScreen(new GameMenuScreen());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Disable Minecraft 1.21.1 menu blur so panels and buttons stay sharp
    }

    @Override
    protected void init() {
        super.init();
        int x0 = (this.width - CARD_W) / 2;
        int y0 = (this.height - CARD_H) / 2;
        int btnX = x0 + 18;
        int btnW = CARD_W - 36;
        int btnH = 20;
        int startY = y0 + 50;
        int gap = 24;

        this.addRenderableWidget(
                Button.builder(Component.literal("Inventory"), b -> openMmoInventory())
                        .bounds(btnX, startY, btnW, btnH)
                        .build()
        );

        this.addRenderableWidget(
                Button.builder(Component.literal("Status (C)"), b -> {
                            if (this.minecraft != null) {
                                this.minecraft.setScreen(new PlayerStatusScreen());
                            }
                        })
                        .bounds(btnX, startY + gap, btnW, btnH)
                        .build()
        );

        Button skillBtn = this.addRenderableWidget(
                Button.builder(Component.literal("Skill (Soon)"), b -> {})
                        .bounds(btnX, startY + gap * 2, btnW, btnH)
                        .build()
        );
        skillBtn.active = false;

        this.addRenderableWidget(
                Button.builder(Component.literal("Passive Tree (K)"), b -> {
                            if (this.minecraft != null) {
                                this.minecraft.setScreen(new PassiveSkillTreeScreen());
                            }
                        })
                        .bounds(btnX, startY + gap * 3, btnW, btnH)
                        .build()
        );

        this.addRenderableWidget(
                Button.builder(Component.literal("Options"), b -> {
                            if (this.minecraft != null) {
                                this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options));
                            }
                        })
                        .bounds(btnX, startY + gap * 4, btnW, btnH)
                        .build()
        );

        this.addRenderableWidget(
                Button.builder(Component.literal("Save & Quit"), b -> saveAndQuit())
                        .bounds(btnX, startY + gap * 5, btnW, btnH)
                        .build()
        );
    }

    private void openMmoInventory() {
        EpicFightMod.LOGGER.info("[MMO Inventory] Requesting open from GameMenuScreen");
        EpicFightNetworkManager.sendToServer(CPOpenMmoInventory.INSTANCE);
    }

    private void saveAndQuit() {
        Minecraft mc = this.minecraft;
        if (mc == null) return;
        boolean local = mc.isLocalServer();
        if (mc.level != null) {
            mc.level.disconnect();
        }
        if (local) {
            mc.disconnect(new net.minecraft.client.gui.screens.GenericMessageScreen(Component.translatable("menu.savingLevel")));
        } else {
            mc.disconnect();
        }
        mc.setScreen(new TitleScreen());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0x990A0807);

        int x0 = (this.width - CARD_W) / 2;
        int y0 = (this.height - CARD_H) / 2;

        g.fill(x0 + 3, y0 + 3, x0 + CARD_W + 3, y0 + CARD_H + 3, 0x88000000);
        RpgGuiTheme.drawPanel(g, x0, y0, CARD_W, CARD_H);

        // Header strip
        g.fill(x0 + 4, y0 + 4, x0 + CARD_W - 4, y0 + 24, 0x44000000);
        g.fill(x0 + 4, y0 + 24, x0 + CARD_W - 4, y0 + 25, COLOR_DARK_LINE);
        g.drawString(this.font, "> MENU", x0 + 12, y0 + 10, COLOR_TITLE, true);

        this.closeBtnX = x0 + CARD_W - CLOSE_SIZE - 6;
        this.closeBtnY = y0 + 6;
        boolean hoverClose = mouseX >= this.closeBtnX && mouseX <= this.closeBtnX + CLOSE_SIZE
                && mouseY >= this.closeBtnY && mouseY <= this.closeBtnY + CLOSE_SIZE;
        RpgGuiTheme.drawCloseIcon(g, this.closeBtnX, this.closeBtnY, CLOSE_SIZE, hoverClose);

        // Subtitle showing Level & Skill Points
        Minecraft mc = this.minecraft;
        if (mc != null && mc.player != null) {
            int pts = PlayerSkillTreeData.getClientSkillPoints();
            String sub = "Lv. " + mc.player.experienceLevel + "  •  Skill Pts: " + pts;
            g.drawCenteredString(this.font, sub, this.width / 2, y0 + 33, pts > 0 ? COLOR_GOOD : COLOR_MUTED);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0
                && mouseX >= this.closeBtnX && mouseX <= this.closeBtnX + CLOSE_SIZE
                && mouseY >= this.closeBtnY && mouseY <= this.closeBtnY + CLOSE_SIZE) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.6F));
            this.onClose();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (EpicFightKeyMappings.OPEN_GAME_MENU.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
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
}
