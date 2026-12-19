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
    private static final ResourceLocation BG_STONE = ResourceLocation.withDefaultNamespace("textures/block/deepslate.png");
    private static final ResourceLocation[] DEEPSLATE_ORES = {
            ResourceLocation.withDefaultNamespace("textures/block/deepslate_coal_ore.png"),
            ResourceLocation.withDefaultNamespace("textures/block/deepslate_iron_ore.png"),
            ResourceLocation.withDefaultNamespace("textures/block/deepslate_copper_ore.png"),
            ResourceLocation.withDefaultNamespace("textures/block/deepslate_gold_ore.png"),
            ResourceLocation.withDefaultNamespace("textures/block/deepslate_redstone_ore.png"),
            ResourceLocation.withDefaultNamespace("textures/block/deepslate_lapis_ore.png"),
            ResourceLocation.withDefaultNamespace("textures/block/deepslate_diamond_ore.png"),
            ResourceLocation.withDefaultNamespace("textures/block/deepslate_emerald_ore.png")
    };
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
                    case LARGE -> 0xFFB8963A;
                    case MEDIUM -> 0xFF4F6B8E;
                    default -> 0xFF3E4658;
                };
            }

            if (isCore) {
                // Grand Golden Star Origin Core (outer rotated diamond + beveled square + 4 branch gems)
                drawDiamond(guiGraphics, nx, ny, half + 10, 0x77000000);
                drawDiamond(guiGraphics, nx, ny, half + 7, isHovered ? 0xFFFFFFFF : 0xFFE6C200);
                drawDiamond(guiGraphics, nx, ny, half + 4, 0xFF1A160B);
                guiGraphics.fill(nx - half, ny - half, nx + half, ny + half, borderCol);
                guiGraphics.fill(nx - half + 2, ny - half + 2, nx + half - 2, ny + half - 2, 0xFF12100A);
                guiGraphics.fill(nx - 14, ny - 14, nx + 14, ny + 14, 0xFF33270B);
                drawDiamond(guiGraphics, nx, ny, 12, 0xFFE6C200);
                drawDiamond(guiGraphics, nx, ny, 6, 0xFFFFF5B8);
                // 4 directional branch gems
                guiGraphics.fill(nx - 4, ny - half - 4, nx + 4, ny - half + 3, SkillTreeBranch.STR.getColor());
                guiGraphics.fill(nx - 4, ny + half - 3, nx + 4, ny + half + 4, SkillTreeBranch.VIT.getColor());
                guiGraphics.fill(nx + half - 3, ny - 4, nx + half + 4, ny + 4, SkillTreeBranch.AGI.getColor());
                guiGraphics.fill(nx - half - 4, ny - 4, nx - half + 3, ny + 4, SkillTreeBranch.INT.getColor());
            } else if (node.getTier() == PassiveNode.Tier.LARGE) {
                // KEYSTONE (LARGE): Grand Octagon + Rotated Gold Backing Diamond + Corner Rivets
                drawDiamond(guiGraphics, nx, ny, half + 10, 0x88000000);
                drawDiamond(guiGraphics, nx, ny, half + 8, isHovered ? 0xFFFFFFFF : (isAllocated ? borderCol : 0xFF8C7232));
                drawDiamond(guiGraphics, nx, ny, half + 5, 0xFF131620);
                drawOctagonFrame(guiGraphics, nx, ny, half + 4, isHovered ? 0xFFFFFFFF : (isAllocated ? 0xFFFFE57F : 0xFFE6C200), 0xFF141822);
                drawOctagonFrame(guiGraphics, nx, ny, half + 2, borderCol, 0xFF0E1016);
                // 4 bright gold corner rivets
                int rv = isAllocated ? 0xFFFFF0A0 : 0xFFE6C200;
                guiGraphics.fill(nx - half - 5, ny - half - 5, nx - half - 1, ny - half - 1, rv);
                guiGraphics.fill(nx + half + 1, ny - half - 5, nx + half + 5, ny - half - 1, rv);
                guiGraphics.fill(nx - half - 5, ny + half + 1, nx - half - 1, ny + half + 5, rv);
                guiGraphics.fill(nx + half + 1, ny + half + 1, nx + half + 5, ny + half + 5, rv);
            } else if (node.getTier() == PassiveNode.Tier.MEDIUM) {
                // NOTABLE (MEDIUM): Chamfered Octagonal RPG Frame + Side Notches
                drawOctagonFrame(guiGraphics, nx + 2, ny + 2, half + 3, 0x88000000, 0x88000000);
                drawOctagonFrame(guiGraphics, nx, ny, half + 3, borderCol, 0xFF10141D);
                guiGraphics.renderOutline(nx - half - 1, ny - half - 1, (half + 1) * 2, (half + 1) * 2, isAllocated ? borderCol : 0xFF2B3548);
                // Subtle metallic side notches
                int notch = isAllocated ? 0xFFFFFFFF : (isAvailable ? 0xFFE6C200 : 0xFF7B90B0);
                guiGraphics.fill(nx - 2, ny - half - 4, nx + 2, ny - half - 2, notch);
                guiGraphics.fill(nx - 2, ny + half + 2, nx + 2, ny + half + 4, notch);
                guiGraphics.fill(nx - half - 4, ny - 2, nx - half - 2, ny + 2, notch);
                guiGraphics.fill(nx + half + 2, ny - 2, nx + half + 4, ny + 2, notch);
            } else {
                // MINOR (SMALL): Sleek Rotated Diamond Socket
                drawDiamond(guiGraphics, nx + 1, ny + 2, half + 4, 0x88000000);
                drawDiamond(guiGraphics, nx, ny, half + 4, borderCol);
                drawDiamond(guiGraphics, nx, ny, half + 2, 0xFF0E1016);
                // Clean inner dark square backing for icon
                guiGraphics.fill(nx - half, ny - half, nx + half, ny + half, 0xFF0D1016);
            }

            if (!isCore && node.getIcon() != null) {
                float bright = isAllocated ? 1.0F : (isAvailable ? 0.88F : (isHovered ? 0.94F : 0.48F));
                RenderSystem.setShaderColor(bright, bright, bright, 1.0F);
                int iconHalf = node.getTier() == PassiveNode.Tier.SMALL ? half - 2 : half;
                guiGraphics.blit(node.getIcon(), nx - iconHalf, ny - iconHalf, 0.0F, 0.0F, iconHalf * 2, iconHalf * 2, iconHalf * 2, iconHalf * 2);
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

        // 5. Epic Fight–style tiered RPG tooltip
        if (hoveredNode != null) {
            drawEpicFightTooltip(guiGraphics, hoveredNode, allocated, mouseX, mouseY);
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private void renderStoneBackground(GuiGraphics guiGraphics) {
        int tile = Math.max(16, Math.round(32 * Mth.clamp(this.zoom, 0.5F, 1.5F)));
        int startTileX = Mth.floor(-this.panX / tile) - 1;
        int startTileY = Mth.floor(-this.panY / tile) - 1;
        int cols = this.width / tile + 3;
        int rows = this.height / tile + 3;
        int offsetX = startTileX * tile + Math.round(this.panX);
        int offsetY = startTileY * tile + Math.round(this.panY);

        for (int r = 0; r < rows; r++) {
            int ty = startTileY + r;
            int py = offsetY + r * tile;
            for (int c = 0; c < cols; c++) {
                int tx = startTileX + c;
                int px = offsetX + c * tile;
                ResourceLocation ore = pickOreVeinTile(tx, ty);
                if (ore != null) {
                    RenderSystem.setShaderColor(0.64F, 0.66F, 0.72F, 1.0F);
                    guiGraphics.blit(ore, px, py, 0.0F, 0.0F, tile, tile, tile, tile);
                } else {
                    // Subtle per-block shade variation so the natural deepslate wall blends seamlessly with ore veins
                    float v = 0.39F + (tileHash(tx, ty, 71) & 0x0F) * 0.004F;
                    RenderSystem.setShaderColor(v, v + 0.02F, v + 0.06F, 1.0F);
                    guiGraphics.blit(BG_STONE, px, py, 0.0F, 0.0F, tile, tile, tile, tile);
                }
            }
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        // Subtle vignette to make glowing redstone & keystones pop
        guiGraphics.fillGradient(0, 0, this.width, 64, 0x88000000, 0x00000000);
        guiGraphics.fillGradient(0, this.height - 64, this.width, this.height, 0x00000000, 0x88000000);
    }

    /**
     * Deterministic chunk-style vein generator: groups 2–4 tiles of the same deepslate ore
     * anchored to world tile coordinates (tx, ty) so veins pan seamlessly with the stone.
     */
    private static ResourceLocation pickOreVeinTile(int tx, int ty) {
        int cellX = Math.floorDiv(tx, 6);
        int cellY = Math.floorDiv(ty, 6);
        int h = tileHash(cellX, cellY, 9137);
        // ~42% of 6x6 stone cells spawn a small ore vein
        if ((h & 0xFF) > 108) {
            return null;
        }
        int cx = cellX * 6 + ((h >>> 8) & 3) + 1;
        int cy = cellY * 6 + ((h >>> 12) & 3) + 1;
        int dx = tx - cx;
        int dy = ty - cy;
        if (dx * dx + dy * dy > 2) {
            return null;
        }
        // Shape cluster organically (skip corners randomly)
        if ((Math.abs(dx) + Math.abs(dy) >= 2) && (tileHash(tx, ty, 331) & 1) == 0) {
            return null;
        }
        int roll = (h >>> 16) % 100;
        if (roll < 24) return DEEPSLATE_ORES[0];      // Coal
        if (roll < 46) return DEEPSLATE_ORES[1];      // Iron
        if (roll < 62) return DEEPSLATE_ORES[2];      // Copper
        if (roll < 74) return DEEPSLATE_ORES[3];      // Gold
        if (roll < 84) return DEEPSLATE_ORES[4];      // Redstone
        if (roll < 91) return DEEPSLATE_ORES[5];      // Lapis
        if (roll < 97) return DEEPSLATE_ORES[6];      // Diamond
        return DEEPSLATE_ORES[7];                     // Emerald
    }

    private static int tileHash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }

    private static void drawDiamond(GuiGraphics g, int cx, int cy, int r, int argb) {
        for (int dy = -r; dy <= r; dy++) {
            int span = r - Math.abs(dy);
            g.fill(cx - span, cy + dy, cx + span + 1, cy + dy + 1, argb);
        }
    }

    private static void drawOctagonFrame(GuiGraphics g, int cx, int cy, int r, int borderCol, int fillCol) {
        int cut = Math.max(3, r / 3);
        // Outer border octagon
        g.fill(cx - r + cut, cy - r, cx + r - cut, cy + r, borderCol);
        g.fill(cx - r, cy - r + cut, cx + r, cy + r - cut, borderCol);
        // Inner dark socket
        int ir = r - 2;
        int ic = Math.max(2, cut - 1);
        g.fill(cx - ir + ic, cy - ir, cx + ir - ic, cy + ir, fillCol);
        g.fill(cx - ir, cy - ir + ic, cx + ir, cy + ir - ic, fillCol);
    }

    private void drawEpicFightTooltip(GuiGraphics g, PassiveNode node, Set<String> allocated, int mouseX, int mouseY) {
        boolean isCore = PassiveSkillTree.START_NODE_ID.equals(node.getId());
        boolean isAlloc = allocated.contains(node.getId());
        boolean isAvail = PlayerSkillTreeData.canClientAllocate(node.getId());

        String tierLabel;
        int tierColor;
        if (isCore) {
            tierLabel = "ORIGIN";
            tierColor = 0xFFFFE066;
        } else {
            switch (node.getTier()) {
                case LARGE -> {
                    tierLabel = "KEYSTONE";
                    tierColor = 0xFFFFB703;
                }
                case MEDIUM -> {
                    tierLabel = "RARE";
                    tierColor = 0xFF38BDF8;
                }
                default -> {
                    tierLabel = "COMMON";
                    tierColor = 0xFFA8B2C8;
                }
            }
        }

        String statLine = null;
        if (node.getStatType() != SkillTreeStatType.NONE) {
            String valStr = node.getStatType().isPercentage()
                    ? "+" + (node.getAmount() * 100.0 == Math.rint(node.getAmount() * 100.0)
                            ? String.valueOf(Math.round(node.getAmount() * 100.0))
                            : String.format("%.1f", node.getAmount() * 100.0)) + "%"
                    : "+" + (node.getAmount() == Math.rint(node.getAmount())
                            ? String.valueOf(Math.round(node.getAmount()))
                            : String.format("%.1f", node.getAmount()));
            statLine = "▸ " + valStr + " " + node.getStatType().getDisplayName();
        }

        String statusText;
        int statusColor;
        if (isAlloc) {
            statusText = "✓ ALLOCATED";
            statusColor = 0xFF4ADE80;
        } else if (isAvail) {
            statusText = "◆ CLICK TO ALLOCATE (1 PT)";
            statusColor = 0xFFFFE066;
        } else {
            statusText = "✖ LOCKED";
            statusColor = 0xFF717B90;
        }

        int pillW = Math.round(this.font.width(tierLabel) * 0.68F) + 8;
        int titleW = this.font.width(node.getName()) + pillW + 18;
        int branchW = this.font.width(node.getBranch().getDisplayName()) + 28;
        int statW = statLine != null ? this.font.width(statLine) + 18 : 0;
        int statusW = Math.round(this.font.width(statusText) * 0.78F) + 18;

        int cardW = Math.max(146, Math.max(Math.max(titleW, branchW), Math.max(statW, statusW)));
        int cardH = statLine != null ? 64 : 50;

        int tx = mouseX + 14;
        int ty = mouseY - 12;
        if (tx + cardW + 6 > this.width) tx = mouseX - cardW - 14;
        if (ty + cardH + 6 > this.height) ty = this.height - cardH - 6;
        if (tx < 6) tx = 6;
        if (ty < 6) ty = 6;

        // Bring tooltip cleanly above everything
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 400.0F);

        // Soft drop shadow + dark obsidian backing
        g.fill(tx + 2, ty + 2, tx + cardW + 3, ty + cardH + 3, 0x99000000);
        g.fill(tx, ty, tx + cardW, ty + cardH, 0xF20B0D14);
        // Subtle top tier glow header tint
        int headerTint = (0x36 << 24) | (tierColor & 0x00FFFFFF);
        g.fillGradient(tx + 1, ty + 1, tx + cardW - 1, ty + 20, headerTint, 0x00000000);
        // Double tiered border + corner gems
        g.renderOutline(tx - 1, ty - 1, cardW + 2, cardH + 2, 0xFF06070A);
        g.renderOutline(tx, ty, cardW, cardH, tierColor);
        g.fill(tx, ty, tx + 3, ty + 3, tierColor);
        g.fill(tx + cardW - 3, ty, tx + cardW, ty + 3, tierColor);
        g.fill(tx, ty + cardH - 3, tx + 3, ty + cardH, tierColor);
        g.fill(tx + cardW - 3, ty + cardH - 3, tx + cardW, ty + cardH, tierColor);

        // Title + Rarity Pill
        g.drawString(this.font, node.getName(), tx + 7, ty + 7, tierColor, true);
        int pillX = tx + cardW - pillW - 6;
        g.fill(pillX, ty + 6, pillX + pillW, ty + 16, (0x44 << 24) | (tierColor & 0x00FFFFFF));
        g.renderOutline(pillX, ty + 6, pillW, 10, tierColor);
        g.pose().pushPose();
        g.pose().translate(pillX + 4, ty + 8, 0.0F);
        g.pose().scale(0.68F, 0.68F, 1.0F);
        g.drawString(this.font, tierLabel, 0, 0, tierColor, true);
        g.pose().popPose();

        // Crisp divider
        g.fill(tx + 6, ty + 20, tx + cardW - 6, ty + 21, 0xFF282F40);

        // Branch badge
        int brCol = node.getBranch().getColor();
        g.fill(tx + 7, ty + 26, tx + 13, ty + 32, brCol);
        g.drawString(this.font, node.getBranch().getDisplayName() + " Branch", tx + 17, ty + 25, 0xFFD0D8EA, true);

        // Stat line
        int footerY = ty + 38;
        if (statLine != null) {
            g.drawString(this.font, statLine, tx + 7, ty + 37, 0xFF7DD3FC, true);
            footerY = ty + 51;
        }

        // Status footer
        g.pose().pushPose();
        g.pose().translate(tx + 7, footerY, 0.0F);
        g.pose().scale(0.78F, 0.78F, 1.0F);
        g.drawString(this.font, statusText, 0, 0, statusColor, true);
        g.pose().popPose();

        g.pose().popPose();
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
