package yesman.epicfight.client.gui.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPAllocateSkillNode;
import yesman.epicfight.world.skilltree.PassiveNode;
import yesman.epicfight.world.skilltree.PassiveSkillTree;
import yesman.epicfight.world.skilltree.PlayerSkillTreeData;
import yesman.epicfight.world.skilltree.SkillTreeBranch;
import yesman.epicfight.world.skilltree.SkillTreeStatType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = EpicFightMod.MODID, value = Dist.CLIENT)
public class PassiveSkillTreeScreen extends Screen {
    private static final ResourceLocation BG_STONE = ResourceLocation.withDefaultNamespace("textures/block/cobbled_deepslate.png");
    private static final ResourceLocation REDSTONE_LINE = ResourceLocation.withDefaultNamespace("textures/block/redstone_dust_line0.png");
    private static final ResourceLocation REDSTONE_DOT = ResourceLocation.withDefaultNamespace("textures/block/redstone_dust_dot.png");

    private static final int WIRE_THICKNESS = 14;

    private float panX = 0.0F;
    private float panY = 0.0F;
    private float zoom = 0.32F;
    private boolean dragging = false;
    private double dragDistance = 0.0;
    private final long openTimeNanos = System.nanoTime();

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
        float time = (System.nanoTime() - this.openTimeNanos) / 1_000_000_000.0F;
        float pulse = 0.88F + 0.12F * Mth.sin(time * 3.8F);

        // 1. Tiled carved cobbled_deepslate stone background (automatically uses active resource pack!)
        renderStoneBackground(guiGraphics);

        float centerX = this.width / 2.0F + this.panX;
        float centerY = this.height / 2.0F + this.panY;
        Set<String> allocated = PlayerSkillTreeData.getClientAllocatedNodes();

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(centerX, centerY, 0.0F);
        guiGraphics.pose().scale(this.zoom, this.zoom, 1.0F);

        // 1.5 Soft PoE2-style radial constellation aura behind every LARGE Keystone / Hub
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        for (PassiveNode node : PassiveSkillTree.getAllNodes()) {
            if (node.getTier() == PassiveNode.Tier.LARGE) {
                boolean isCore = PassiveSkillTree.START_NODE_ID.equals(node.getId());
                boolean isAlloc = allocated.contains(node.getId());
                int col = node.getBranch().getColor();
                float ar = ((col >> 16) & 0xFF) / 255.0F;
                float ag = ((col >> 8) & 0xFF) / 255.0F;
                float ab = (col & 0xFF) / 255.0F;
                float rad = isCore ? 118.0F : 92.0F;
                float alpha = isAlloc ? 0.30F * pulse : 0.14F;
                drawRadialAura(guiGraphics, node.getX(), node.getY(), rad, ar, ag, ab, alpha);
            }
        }

        // 2. Draw strictly orthogonal (90-degree) tinted Redstone wires between connected nodes
        for (PassiveNode node : PassiveSkillTree.getAllNodes()) {
            for (String neighborId : node.getNeighbors()) {
                if (node.getId().compareTo(neighborId) < 0) {
                    PassiveNode neighbor = PassiveSkillTree.getNode(neighborId);
                    if (neighbor == null) continue;

                    boolean isCrossBranch = node.getId().startsWith("br_")
                            || neighborId.startsWith("br_")
                            || (node.getBranch() != SkillTreeBranch.CORE
                            && neighbor.getBranch() != SkillTreeBranch.CORE
                            && node.getBranch() != neighbor.getBranch());
                    SkillTreeBranch wireBranch = node.getBranch() != SkillTreeBranch.CORE ? node.getBranch() : neighbor.getBranch();
                    boolean bothAllocated = allocated.contains(node.getId()) && allocated.contains(neighborId);
                    boolean oneAllocated = allocated.contains(node.getId()) || allocated.contains(neighborId);

                    float r;
                    float g;
                    float b;
                    float a = 1.0F;
                    if (bothAllocated) {
                        int col = isCrossBranch ? 0xFFF5D061 : wireBranch.getColor();
                        r = ((col >> 16) & 0xFF) / 255.0F * pulse;
                        g = ((col >> 8) & 0xFF) / 255.0F * pulse;
                        b = (col & 0xFF) / 255.0F * pulse;
                    } else if (oneAllocated) {
                        int col = isCrossBranch ? 0xFFCBA64C : wireBranch.getColor();
                        r = ((col >> 16) & 0xFF) / 255.0F * 0.58F;
                        g = ((col >> 8) & 0xFF) / 255.0F * 0.58F;
                        b = (col & 0xFF) / 255.0F * 0.58F;
                    } else {
                        // Dim unpowered redstone resting on dark stone (cross-bridges slightly warmer tint so paths read cleanly)
                        r = isCrossBranch ? 0.36F : 0.28F;
                        g = isCrossBranch ? 0.33F : 0.29F;
                        b = isCrossBranch ? 0.26F : 0.32F;
                        a = 0.88F;
                    }

                    int x0 = Math.round(node.getX());
                    int y0 = Math.round(node.getY());
                    int x1 = Math.round(neighbor.getX());
                    int y1 = Math.round(neighbor.getY());
                    drawZigzagRedstone(guiGraphics, x0, y0, x1, y1, r, g, b, a, false);
                }
            }
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();

        // 3. Draw nodes with sliced RPG skill icons
        PassiveNode hoveredNode = null;
        float worldMouseX = (mouseX - centerX) / this.zoom;
        float worldMouseY = (mouseY - centerY) / this.zoom;

        for (PassiveNode node : PassiveSkillTree.getAllNodes()) {
            boolean isCore = PassiveSkillTree.START_NODE_ID.equals(node.getId());
            int half = isCore ? 24 : node.getTier().getHalfSize();
            boolean isAllocated = allocated.contains(node.getId());
            boolean isAvailable = PlayerSkillTreeData.canClientAllocate(node.getId());
            boolean isHovered = Math.abs(worldMouseX - node.getX()) <= half + 3 && Math.abs(worldMouseY - node.getY()) <= half + 3;

            if (isHovered) {
                hoveredNode = node;
            }

            int nx = Math.round(node.getX());
            int ny = Math.round(node.getY());

            int borderCol;
            if (isHovered) {
                borderCol = 0xFFFFFFFF;
            } else if (isAllocated) {
                borderCol = node.getBranch().getColor();
            } else if (isAvailable) {
                borderCol = 0xFFE6C200;
            } else {
                borderCol = switch (node.getTier()) {
                    case LARGE -> 0xFF7B6B46;
                    case MEDIUM -> 0xFF4D5668;
                    default -> 0xFF2F3542;
                };
            }

            // Soft drop shadow on stone
            guiGraphics.fill(nx - half - 1, ny - half - 1, nx + half + 4, ny + half + 4, 0x88000000);
            // Tiered RPG frame (SMALL = thin, MEDIUM = solid bevel, LARGE = ornate double gold-corner keystone!)
            if (node.getTier() == PassiveNode.Tier.LARGE && !isCore) {
                guiGraphics.fill(nx - half - 4, ny - half - 4, nx + half + 4, ny + half + 4, isAllocated ? borderCol : 0xFF232732);
                guiGraphics.renderOutline(nx - half - 4, ny - half - 4, (half + 4) * 2, (half + 4) * 2, isHovered ? 0xFFFFFFFF : (isAllocated ? 0xFFFFE57F : 0xFFB8963A));
                // Ornate corner rivets
                int rv = 0xFFE6C200;
                guiGraphics.fill(nx - half - 4, ny - half - 4, nx - half - 1, ny - half - 1, rv);
                guiGraphics.fill(nx + half + 1, ny - half - 4, nx + half + 4, ny - half - 1, rv);
                guiGraphics.fill(nx - half - 4, ny + half + 1, nx - half - 1, ny + half + 4, rv);
                guiGraphics.fill(nx + half + 1, ny + half + 1, nx + half + 4, ny + half + 4, rv);
            }
            int framePad = node.getTier() == PassiveNode.Tier.SMALL ? 1 : 2;
            guiGraphics.fill(nx - half - framePad, ny - half - framePad, nx + half + framePad, ny + half + framePad, borderCol);
            guiGraphics.fill(nx - half, ny - half, nx + half, ny + half, 0xFF0E1016);

            if (isCore) {
                // Golden Origin Hub with 4 directional branch pips
                guiGraphics.fill(nx - 14, ny - 14, nx + 14, ny + 14, 0xFF2B220A);
                guiGraphics.fill(nx - 9, ny - 9, nx + 9, ny + 9, 0xFFE6C200);
                guiGraphics.fill(nx - 5, ny - 5, nx + 5, ny + 5, 0xFFFFF3B0);
                guiGraphics.fill(nx - 3, ny - half - 2, nx + 3, ny - half + 2, SkillTreeBranch.STR.getColor());
                guiGraphics.fill(nx - 3, ny + half - 2, nx + 3, ny + half + 2, SkillTreeBranch.VIT.getColor());
                guiGraphics.fill(nx + half - 2, ny - 3, nx + half + 2, ny + 3, SkillTreeBranch.AGI.getColor());
                guiGraphics.fill(nx - half - 2, ny - 3, nx - half + 2, ny + 3, SkillTreeBranch.INT.getColor());
            } else if (node.getIcon() != null) {
                float bright = isAllocated ? 1.0F : (isAvailable ? 0.85F : (isHovered ? 0.90F : 0.45F));
                RenderSystem.setShaderColor(bright, bright, bright, 1.0F);
                guiGraphics.blit(node.getIcon(), nx - half, ny - half, 0.0F, 0.0F, half * 2, half * 2, half * 2, half * 2);
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
        }

        // Branch & sub-theme labels floating neatly inside each quadrant
        drawBranchLabel(guiGraphics, "STR", 0, -82, SkillTreeBranch.STR.getColor());
        drawBranchLabel(guiGraphics, "VIT", 0, 82, SkillTreeBranch.VIT.getColor());
        drawBranchLabel(guiGraphics, "AGI", 86, 0, SkillTreeBranch.AGI.getColor());
        drawBranchLabel(guiGraphics, "INT", -86, 0, SkillTreeBranch.INT.getColor());
        drawBranchLabel(guiGraphics, "Crit Dmg", -200, -490, 0xFFFF8787);
        drawBranchLabel(guiGraphics, "Atk Dmg", 200, -490, 0xFFFF8787);
        drawBranchLabel(guiGraphics, "Armor", -200, 490, 0xFF8CE99A);
        drawBranchLabel(guiGraphics, "Max HP", 200, 490, 0xFF8CE99A);
        drawBranchLabel(guiGraphics, "Crit Rate", 490, -200, 0xFFFFE066);
        drawBranchLabel(guiGraphics, "Atk Spd", 490, 200, 0xFFFFE066);
        drawBranchLabel(guiGraphics, "Spell", -490, -200, 0xFF7DD3FC);
        drawBranchLabel(guiGraphics, "Mana/CD", -490, 200, 0xFF7DD3FC);

        guiGraphics.pose().popPose();

        // 4. Top-left HUD info card + Branch Legend
        int points = PlayerSkillTreeData.getClientSkillPoints();
        int unlocked = 0;
        for (String id : allocated) {
            if (!PassiveSkillTree.START_NODE_ID.equals(id) && PassiveSkillTree.getNode(id) != null) {
                unlocked++;
            }
        }
        guiGraphics.fill(10, 10, 186, 62, 0xCC0D1016);
        guiGraphics.renderOutline(10, 10, 176, 52, 0xFF3E4658);
        guiGraphics.drawString(this.font, "PASSIVE SKILL TREE", 18, 17, 0xFFE6C200, true);
        guiGraphics.drawString(this.font, "Skill Points: " + points, 18, 31, points > 0 ? 0xFF40C057 : 0xFFAAAAAA, true);
        int totalSelectable = Math.max(0, PassiveSkillTree.getAllNodes().size() - 1);
        guiGraphics.drawString(this.font, "Allocated: " + unlocked + " / " + totalSelectable, 18, 45, 0xFF9AA4B8, true);

        // Top-right 4-branch color legend
        int lx = this.width - 102;
        guiGraphics.fill(lx, 10, this.width - 10, 74, 0xCC0D1016);
        guiGraphics.renderOutline(lx, 10, 92, 64, 0xFF3E4658);
        drawLegendRow(guiGraphics, lx + 8, 17, SkillTreeBranch.STR, "STR (Red)");
        drawLegendRow(guiGraphics, lx + 8, 31, SkillTreeBranch.AGI, "AGI (Yellow)");
        drawLegendRow(guiGraphics, lx + 8, 45, SkillTreeBranch.INT, "INT (Blue)");
        drawLegendRow(guiGraphics, lx + 8, 59, SkillTreeBranch.VIT, "VIT (Green)");

        // Bottom control hint
        guiGraphics.fill(8, this.height - 20, 272, this.height - 4, 0xAA0D1016);
        guiGraphics.drawString(this.font, "Drag: Pan  |  Scroll: Zoom  |  R: Reset  |  K: Close", 14, this.height - 16, 0xFFC5CDDD, true);

        // 5. Tooltip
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

    private void renderStoneBackground(GuiGraphics guiGraphics) {
        int tile = Math.max(16, Math.round(32 * Mth.clamp(this.zoom, 0.5F, 1.5F)));
        int offsetX = ((Math.round(this.panX) % tile) + tile) % tile - tile;
        int offsetY = ((Math.round(this.panY) % tile) + tile) % tile - tile;

        RenderSystem.setShaderColor(0.36F, 0.38F, 0.43F, 1.0F);
        for (int y = offsetY; y < this.height + tile; y += tile) {
            for (int x = offsetX; x < this.width + tile; x += tile) {
                guiGraphics.blit(BG_STONE, x, y, 0.0F, 0.0F, tile, tile, tile, tile);
            }
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        // Subtle top/bottom vignette to make glowing redstone pop
        guiGraphics.fillGradient(0, 0, this.width, 60, 0x88000000, 0x00000000);
        guiGraphics.fillGradient(0, this.height - 60, this.width, this.height, 0x00000000, 0x88000000);
    }

    /**
     * Draws stepped 90-degree Z-bend / S-bend Minecraft redstone_dust_line0 wires with redstone_dust_dot corners.
     * Offset paths step through a crisp midpoint Z-bend (no diagonals, no boring single L-bend!),
     * while cross-branch bridges frame the outer perimeter cleanly.
     */
    private static void drawZigzagRedstone(GuiGraphics g, int x0, int y0, int x1, int y1, float r, float gr, float b, float a, boolean outwardCorner) {
        RenderSystem.setShaderColor(r, gr, b, a);
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        if (dx == 0) {
            drawVerticalRedstone(g, x0, Math.min(y0, y1), Math.max(y0, y1));
        } else if (dy == 0) {
            drawHorizontalRedstone(g, Math.min(x0, x1), Math.max(x0, x1), y0);
        } else if (outwardCorner) {
            // Stepped outer highway L-frame (farthest corner from Origin)
            int cx = Math.abs(x0) >= Math.abs(x1) ? x0 : x1;
            int cy = Math.abs(y0) >= Math.abs(y1) ? y0 : y1;
            int otherX = (cx == x0) ? x1 : x0;
            int otherY = (cy == y0) ? y1 : y0;
            drawHorizontalRedstone(g, Math.min(cx, otherX), Math.max(cx, otherX), cy);
            drawVerticalRedstone(g, cx, Math.min(cy, otherY), Math.max(cy, otherY));
            drawCornerDot(g, cx, cy);
        } else if (dx >= dy) {
            // Horizontal Z-bend: (x0,y0) -> (midX,y0) -> (midX,y1) -> (x1,y1)
            int midX = (x0 + x1) / 2;
            drawHorizontalRedstone(g, Math.min(x0, midX), Math.max(x0, midX), y0);
            drawVerticalRedstone(g, midX, Math.min(y0, y1), Math.max(y0, y1));
            drawHorizontalRedstone(g, Math.min(midX, x1), Math.max(midX, x1), y1);
            drawCornerDot(g, midX, y0);
            drawCornerDot(g, midX, y1);
        } else {
            // Vertical Z-bend: (x0,y0) -> (x0,midY) -> (x1,midY) -> (x1,y1)
            int midY = (y0 + y1) / 2;
            drawVerticalRedstone(g, x0, Math.min(y0, midY), Math.max(y0, midY));
            drawHorizontalRedstone(g, Math.min(x0, x1), Math.max(x0, x1), midY);
            drawVerticalRedstone(g, x1, Math.min(midY, y1), Math.max(midY, y1));
            drawCornerDot(g, x0, midY);
            drawCornerDot(g, x1, midY);
        }
    }

    private static void drawCornerDot(GuiGraphics g, int cx, int cy) {
        g.blit(REDSTONE_DOT, cx - WIRE_THICKNESS / 2, cy - WIRE_THICKNESS / 2, 0.0F, 0.0F, WIRE_THICKNESS, WIRE_THICKNESS, WIRE_THICKNESS, WIRE_THICKNESS);
    }

    private static void drawVerticalRedstone(GuiGraphics g, int x, int yMin, int yMax) {
        int seg = WIRE_THICKNESS;
        int half = seg / 2;
        for (int y = yMin; y < yMax; y += seg) {
            int len = Math.min(seg, yMax - y);
            g.blit(REDSTONE_LINE, x - half, y, 0.0F, 0.0F, seg, len, seg, seg);
        }
    }

    private static void drawHorizontalRedstone(GuiGraphics g, int xMin, int xMax, int y) {
        int seg = WIRE_THICKNESS;
        int half = seg / 2;
        for (int x = xMin; x < xMax; x += seg) {
            int len = Math.min(seg, xMax - x);
            g.pose().pushPose();
            g.pose().translate(x + len / 2.0F, y, 0.0F);
            g.pose().mulPose(Axis.ZP.rotationDegrees(90.0F));
            g.blit(REDSTONE_LINE, -half, -len / 2, 0.0F, 0.0F, seg, len, seg, seg);
            g.pose().popPose();
        }
    }

    private static void drawRadialAura(GuiGraphics g, float cx, float cy, float radius, float r, float gr, float b, float centerAlpha) {
        Matrix4f mat = g.pose().last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        bb.addVertex(mat, cx, cy, 0.0F).setColor(r, gr, b, centerAlpha);
        int segs = 24;
        for (int i = 0; i <= segs; i++) {
            float a = (i / (float) segs) * Mth.TWO_PI;
            bb.addVertex(mat, cx + Mth.cos(a) * radius, cy + Mth.sin(a) * radius, 0.0F).setColor(r, gr, b, 0.0F);
        }
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }

    private void drawBranchLabel(GuiGraphics g, String label, int x, int y, int color) {
        int w = this.font.width(label);
        g.fill(x - w / 2 - 4, y - 6, x + w / 2 + 4, y + 6, 0xCC0A0C10);
        g.drawCenteredString(this.font, label, x, y - 4, color);
    }

    private void drawLegendRow(GuiGraphics g, int x, int y, SkillTreeBranch branch, String label) {
        g.fill(x, y + 1, x + 7, y + 8, branch.getColor());
        g.drawString(this.font, label, x + 11, y, 0xFFD8DFEE, true);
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
                    if (PassiveSkillTree.START_NODE_ID.equals(node.getId())) continue;
                    int half = node.getTier().getHalfSize();
                    if (Math.abs(worldMouseX - node.getX()) <= half + 3 && Math.abs(worldMouseY - node.getY()) <= half + 3) {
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
        float prevZoom = this.zoom;
        float nextZoom = Mth.clamp(this.zoom * (scrollY > 0 ? 1.15F : 0.87F), 0.14F, 2.5F);
        // Zoom cleanly around the cursor position
        float cx = this.width / 2.0F + this.panX;
        float cy = this.height / 2.0F + this.panY;
        float wx = ((float) mouseX - cx) / prevZoom;
        float wy = ((float) mouseY - cy) / prevZoom;
        this.zoom = nextZoom;
        this.panX = (float) mouseX - this.width / 2.0F - wx * nextZoom;
        this.panY = (float) mouseY - this.height / 2.0F - wy * nextZoom;
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (EpicFightKeyMappings.OPEN_SKILL_TREE.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_R) {
            this.panX = 0.0F;
            this.panY = 0.0F;
            this.zoom = 0.32F;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
