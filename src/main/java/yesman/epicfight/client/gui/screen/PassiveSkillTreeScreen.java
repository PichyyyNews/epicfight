package yesman.epicfight.client.gui.screen;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPAllocateSkillNode;
import yesman.epicfight.world.skilltree.PassiveNode;
import yesman.epicfight.world.skilltree.PassiveSkillTree;
import yesman.epicfight.world.skilltree.PlayerSkillTreeData;
import yesman.epicfight.world.skilltree.SkillTreeStatType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
public class PassiveSkillTreeScreen extends Screen {
    private float panX = 0.0F;
    private float panY = 0.0F;
    private float zoom = 1.0F;
    private boolean dragging = false;
    private double dragDistance = 0.0;

    public PassiveSkillTreeScreen() {
        super(Component.literal("Passive Skill Tree"));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null && EpicFightKeyMappings.OPEN_SKILL_TREE.consumeClick()) {
            mc.setScreen(new PassiveSkillTreeScreen());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Override to disable Minecraft 1.21.1 menu blur
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Dark PoE2-style backdrop
        guiGraphics.fill(0, 0, this.width, this.height, 0xEE0B0D12);

        float centerX = this.width / 2.0F + this.panX;
        float centerY = this.height / 2.0F + this.panY;

        Set<String> allocated = PlayerSkillTreeData.getClientAllocatedNodes();

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(centerX, centerY, 0.0F);
        guiGraphics.pose().scale(this.zoom, this.zoom, 1.0F);

        // 1. Draw edges
        for (PassiveNode node : PassiveSkillTree.getAllNodes()) {
            for (String neighborId : node.getNeighbors()) {
                if (node.getId().compareTo(neighborId) < 0) {
                    PassiveNode neighbor = PassiveSkillTree.getNode(neighborId);
                    if (neighbor != null) {
                        boolean bothAllocated = allocated.contains(node.getId()) && allocated.contains(neighborId);
                        boolean oneAllocated = allocated.contains(node.getId()) || allocated.contains(neighborId);
                        int lineColor = bothAllocated ? node.getBranch().getColor() : (oneAllocated ? 0xFF7A6A40 : 0xFF2D323E);
                        drawLine(guiGraphics, Math.round(node.getX()), Math.round(node.getY()), Math.round(neighbor.getX()), Math.round(neighbor.getY()), lineColor);
                    }
                }
            }
        }

        // 2. Draw nodes
        PassiveNode hoveredNode = null;
        float worldMouseX = (mouseX - centerX) / this.zoom;
        float worldMouseY = (mouseY - centerY) / this.zoom;

        for (PassiveNode node : PassiveSkillTree.getAllNodes()) {
            int radius = node.isNotable() ? 14 : 10;
            boolean isAllocated = allocated.contains(node.getId());
            boolean isAvailable = PlayerSkillTreeData.canClientAllocate(node.getId());
            boolean isHovered = Math.hypot(worldMouseX - node.getX(), worldMouseY - node.getY()) <= radius + 2;

            if (isHovered) {
                hoveredNode = node;
            }

            int nx = Math.round(node.getX());
            int ny = Math.round(node.getY());

            int borderColor;
            int fillColor;
            if (isAllocated) {
                borderColor = node.getBranch().getColor();
                fillColor = 0xFF1E2430;
            } else if (isAvailable) {
                borderColor = 0xFFE6C200;
                fillColor = 0xFF1A1C22;
            } else {
                borderColor = 0xFF3A404D;
                fillColor = 0xFF111318;
            }

            if (isHovered) {
                borderColor = 0xFFFFFFFF;
            }

            guiGraphics.fill(nx - radius - 2, ny - radius - 2, nx + radius + 2, ny + radius + 2, borderColor);
            guiGraphics.fill(nx - radius, ny - radius, nx + radius, ny + radius, fillColor);

            if (isAllocated) {
                int inner = Math.max(3, radius - 4);
                guiGraphics.fill(nx - inner, ny - inner, nx + inner, ny + inner, node.getBranch().getColor());
            }
        }

        guiGraphics.pose().popPose();

        // 3. Top-left HUD info
        int points = PlayerSkillTreeData.getClientSkillPoints();
        guiGraphics.fill(10, 10, 195, 52, 0xCC12151C);
        guiGraphics.drawString(this.font, "Passive Skill Tree", 18, 16, 0xFFE6C200, true);
        guiGraphics.drawString(this.font, "Skill Points: " + points, 18, 30, points > 0 ? 0xFF40C057 : 0xFFAAAAAA, true);
        guiGraphics.drawString(this.font, "Drag: Pan | Scroll: Zoom | K: Close", 10, this.height - 18, 0xFF888888, true);

        // 4. Tooltip
        if (hoveredNode != null) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.literal(hoveredNode.getName()).withStyle(hoveredNode.isNotable() ? ChatFormatting.GOLD : ChatFormatting.WHITE, ChatFormatting.BOLD));
            tooltip.add(Component.literal("Branch: " + hoveredNode.getBranch().getDisplayName()).withStyle(ChatFormatting.GRAY));
            if (hoveredNode.getStatType() != SkillTreeStatType.NONE) {
                String valStr = hoveredNode.getStatType().isPercentage()
                        ? "+" + Math.round(hoveredNode.getAmount() * 100) + "%"
                        : "+" + hoveredNode.getAmount();
                tooltip.add(Component.literal(valStr + " " + hoveredNode.getStatType().getDisplayName()).withStyle(ChatFormatting.AQUA));
            }
            if (allocated.contains(hoveredNode.getId())) {
                tooltip.add(Component.literal("Allocated").withStyle(ChatFormatting.GREEN));
            } else if (PlayerSkillTreeData.canClientAllocate(hoveredNode.getId())) {
                tooltip.add(Component.literal("Click to Allocate (1 Point)").withStyle(ChatFormatting.YELLOW));
            } else {
                tooltip.add(Component.literal("Locked").withStyle(ChatFormatting.DARK_GRAY));
            }
            guiGraphics.renderComponentTooltip(this.font, tooltip, mouseX, mouseY);
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private static void drawLine(GuiGraphics guiGraphics, int x0, int y0, int x1, int y1, int color) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        if (steps == 0) return;
        for (int i = 0; i <= steps; i++) {
            int x = Math.round(Mth.lerp((float) i / steps, x0, x1));
            int y = Math.round(Mth.lerp((float) i / steps, y0, y1));
            guiGraphics.fill(x - 1, y - 1, x + 1, y + 1, color);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            this.dragging = true;
            this.dragDistance = 0.0;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            this.dragging = false;
            if (this.dragDistance < 5.0) {
                float centerX = this.width / 2.0F + this.panX;
                float centerY = this.height / 2.0F + this.panY;
                float worldMouseX = (float) (mouseX - centerX) / this.zoom;
                float worldMouseY = (float) (mouseY - centerY) / this.zoom;

                for (PassiveNode node : PassiveSkillTree.getAllNodes()) {
                    int radius = node.isNotable() ? 14 : 10;
                    if (Math.hypot(worldMouseX - node.getX(), worldMouseY - node.getY()) <= radius + 2) {
                        if (PlayerSkillTreeData.canClientAllocate(node.getId())) {
                            EpicFightNetworkManager.sendToServer(new CPAllocateSkillNode(node.getId()));
                        }
                        break;
                    }
                }
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.dragging && button == 0) {
            this.panX += (float) dragX;
            this.panY += (float) dragY;
            this.dragDistance += Math.hypot(dragX, dragY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        float nextZoom = Mth.clamp(this.zoom + (float) scrollY * 0.15F, 0.5F, 2.0F);
        this.zoom = nextZoom;
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (EpicFightKeyMappings.OPEN_SKILL_TREE.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
