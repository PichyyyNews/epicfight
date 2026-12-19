package yesman.epicfight.client.gui.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Matrix4f;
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

    private record CachedEdge(PassiveNode a, PassiveNode b, SkillTreeBranch branch, boolean crossBranch) {}

    private final List<CachedEdge> cachedEdges = new ArrayList<>();
    private final List<PassiveNode> keystoneNodes = new ArrayList<>();
    private final int totalSelectable;

    // Reusable per-frame ore tile buckets to avoid GC churn
    @SuppressWarnings("unchecked")
    private final List<int[]>[] oreBuckets = new ArrayList[DEEPSLATE_ORES.length];

    private float panX = 0.0F;
    private float panY = 0.0F;
    private float zoom = 0.32F;
    private boolean dragging = false;
    private double dragDistance = 0.0;
    private final long openTimeNanos = System.nanoTime();

    public PassiveSkillTreeScreen() {
        super(Component.literal("Passive Skill Tree"));
        for (int i = 0; i < DEEPSLATE_ORES.length; i++) {
            this.oreBuckets[i] = new ArrayList<>();
        }
        int selectable = 0;
        for (PassiveNode node : PassiveSkillTree.getAllNodes()) {
            if (!PassiveSkillTree.START_NODE_ID.equals(node.getId())) {
                selectable++;
            }
            if (node.getTier() == PassiveNode.Tier.LARGE) {
                this.keystoneNodes.add(node);
            }
            for (String neighborId : node.getNeighbors()) {
                if (node.getId().compareTo(neighborId) < 0) {
                    PassiveNode neighbor = PassiveSkillTree.getNode(neighborId);
                    if (neighbor == null) continue;
                    boolean cross = node.getId().startsWith("br_")
                            || neighborId.startsWith("br_")
                            || (node.getBranch() != SkillTreeBranch.CORE
                            && neighbor.getBranch() != SkillTreeBranch.CORE
                            && node.getBranch() != neighbor.getBranch());
                    SkillTreeBranch br = node.getBranch() != SkillTreeBranch.CORE ? node.getBranch() : neighbor.getBranch();
                    this.cachedEdges.add(new CachedEdge(node, neighbor, br, cross));
                }
            }
        }
        this.totalSelectable = selectable;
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

        // 1. Batched natural deepslate + ore vein clusters (only ~9 GPU draw calls total!)
        renderStoneBackground(guiGraphics);

        float centerX = this.width / 2.0F + this.panX;
        float centerY = this.height / 2.0F + this.panY;
        float invZoom = 1.0F / this.zoom;
        float viewMinX = -centerX * invZoom - 120.0F;
        float viewMaxX = (this.width - centerX) * invZoom + 120.0F;
        float viewMinY = -centerY * invZoom - 120.0F;
        float viewMaxY = (this.height - centerY) * invZoom + 120.0F;

        Set<String> allocated = PlayerSkillTreeData.getClientAllocatedNodes();

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(centerX, centerY, 0.0F);
        guiGraphics.pose().scale(this.zoom, this.zoom, 1.0F);
        Matrix4f mat = guiGraphics.pose().last().pose();

        // Flush buffered vignette gradients before raw BufferUploader draws
        guiGraphics.flush();

        // 1.5 Soft PoE2-style radial constellation aura behind visible LARGE Keystones / Hub
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        for (PassiveNode node : this.keystoneNodes) {
            float nx = node.getX();
            float ny = node.getY();
            if (nx < viewMinX || nx > viewMaxX || ny < viewMinY || ny > viewMaxY) continue;
            boolean isCore = PassiveSkillTree.START_NODE_ID.equals(node.getId());
            boolean isAlloc = allocated.contains(node.getId());
            int col = node.getBranch().getColor();
            float ar = ((col >> 16) & 0xFF) / 255.0F;
            float ag = ((col >> 8) & 0xFF) / 255.0F;
            float ab = (col & 0xFF) / 255.0F;
            float rad = isCore ? 118.0F : 92.0F;
            float alpha = isAlloc ? 0.30F * pulse : 0.14F;
            drawRadialAura(mat, nx, ny, rad, ar, ag, ab, alpha);
        }

        // 2. BATCHED 90-degree zigzag Redstone wires (2 GPU draw calls for ALL 352 edges!)
        renderBatchedRedstoneWires(mat, allocated, pulse, viewMinX, viewMaxX, viewMinY, viewMaxY);
        RenderSystem.disableBlend();

        // 3. Draw visible nodes (batched single-quad diamonds + crisp frames)
        PassiveNode hoveredNode = null;
        float worldMouseX = (mouseX - centerX) * invZoom;
        float worldMouseY = (mouseY - centerY) * invZoom;

        List<PassiveNode> visibleNodes = new ArrayList<>(128);
        for (PassiveNode node : PassiveSkillTree.getAllNodes()) {
            float nx = node.getX();
            float ny = node.getY();
            if (nx < viewMinX || nx > viewMaxX || ny < viewMinY || ny > viewMaxY) continue;
            visibleNodes.add(node);

            int half = PassiveSkillTree.START_NODE_ID.equals(node.getId()) ? 24 : node.getTier().getHalfSize();
            if (Math.abs(worldMouseX - nx) <= half + 3 && Math.abs(worldMouseY - ny) <= half + 3) {
                hoveredNode = node;
            }
        }

        // Pass A: batch ALL diamond backings & outer gold/shadow diamonds in ONE GPU draw call!
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder dbb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        boolean hasDiamonds = false;
        for (PassiveNode node : visibleNodes) {
            boolean isCore = PassiveSkillTree.START_NODE_ID.equals(node.getId());
            int half = isCore ? 24 : node.getTier().getHalfSize();
            boolean isAllocated = allocated.contains(node.getId());
            boolean isAvailable = PlayerSkillTreeData.canClientAllocate(node.getId());
            boolean isHovered = node == hoveredNode;
            int nx = Math.round(node.getX());
            int ny = Math.round(node.getY());
            int borderCol = resolveBorderColor(node, isHovered, isAllocated, isAvailable);

            if (isCore) {
                emitDiamond(dbb, mat, nx, ny, half + 10, 0x77000000);
                emitDiamond(dbb, mat, nx, ny, half + 7, isHovered ? 0xFFFFFFFF : 0xFFE6C200);
                emitDiamond(dbb, mat, nx, ny, half + 4, 0xFF1A160B);
                hasDiamonds = true;
            } else if (node.getTier() == PassiveNode.Tier.LARGE) {
                emitDiamond(dbb, mat, nx, ny, half + 10, 0x88000000);
                emitDiamond(dbb, mat, nx, ny, half + 8, isHovered ? 0xFFFFFFFF : (isAllocated ? borderCol : 0xFF8C7232));
                emitDiamond(dbb, mat, nx, ny, half + 5, 0xFF131620);
                hasDiamonds = true;
            } else if (node.getTier() == PassiveNode.Tier.SMALL) {
                emitDiamond(dbb, mat, nx + 1, ny + 2, half + 4, 0x88000000);
                emitDiamond(dbb, mat, nx, ny, half + 4, borderCol);
                emitDiamond(dbb, mat, nx, ny, half + 2, 0xFF0E1016);
                hasDiamonds = true;
            }
        }
        if (hasDiamonds) {
            BufferUploader.drawWithShader(dbb.buildOrThrow());
        } else {
            dbb.build();
        }
        RenderSystem.disableBlend();

        // Pass B: inner octagon/square frames & node icons
        for (PassiveNode node : visibleNodes) {
            boolean isCore = PassiveSkillTree.START_NODE_ID.equals(node.getId());
            int half = isCore ? 24 : node.getTier().getHalfSize();
            boolean isAllocated = allocated.contains(node.getId());
            boolean isAvailable = PlayerSkillTreeData.canClientAllocate(node.getId());
            boolean isHovered = node == hoveredNode;
            int nx = Math.round(node.getX());
            int ny = Math.round(node.getY());
            int borderCol = resolveBorderColor(node, isHovered, isAllocated, isAvailable);

            if (isCore) {
                guiGraphics.fill(nx - half, ny - half, nx + half, ny + half, borderCol);
                guiGraphics.fill(nx - half + 2, ny - half + 2, nx + half - 2, ny + half - 2, 0xFF12100A);
                guiGraphics.fill(nx - 14, ny - 14, nx + 14, ny + 14, 0xFF33270B);
                guiGraphics.flush();
                RenderSystem.enableBlend();
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
                BufferBuilder coreD = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                emitDiamond(coreD, mat, nx, ny, 12, 0xFFE6C200);
                emitDiamond(coreD, mat, nx, ny, 6, 0xFFFFF5B8);
                BufferUploader.drawWithShader(coreD.buildOrThrow());
                RenderSystem.disableBlend();
                guiGraphics.fill(nx - 4, ny - half - 4, nx + 4, ny - half + 3, SkillTreeBranch.STR.getColor());
                guiGraphics.fill(nx - 4, ny + half - 3, nx + 4, ny + half + 4, SkillTreeBranch.VIT.getColor());
                guiGraphics.fill(nx + half - 3, ny - 4, nx + half + 4, ny + 4, SkillTreeBranch.AGI.getColor());
                guiGraphics.fill(nx - half - 4, ny - 4, nx - half + 3, ny + 4, SkillTreeBranch.INT.getColor());
            } else if (node.getTier() == PassiveNode.Tier.LARGE) {
                drawOctagonFrame(guiGraphics, nx, ny, half + 4, isHovered ? 0xFFFFFFFF : (isAllocated ? 0xFFFFE57F : 0xFFE6C200), 0xFF141822);
                drawOctagonFrame(guiGraphics, nx, ny, half + 2, borderCol, 0xFF0E1016);
                int rv = isAllocated ? 0xFFFFF0A0 : 0xFFE6C200;
                guiGraphics.fill(nx - half - 5, ny - half - 5, nx - half - 1, ny - half - 1, rv);
                guiGraphics.fill(nx + half + 1, ny - half - 5, nx + half + 5, ny - half - 1, rv);
                guiGraphics.fill(nx - half - 5, ny + half + 1, nx - half - 1, ny + half + 5, rv);
                guiGraphics.fill(nx + half + 1, ny + half + 1, nx + half + 5, ny + half + 5, rv);
            } else if (node.getTier() == PassiveNode.Tier.MEDIUM) {
                drawOctagonFrame(guiGraphics, nx + 2, ny + 2, half + 3, 0x88000000, 0x88000000);
                drawOctagonFrame(guiGraphics, nx, ny, half + 3, borderCol, 0xFF10141D);
                guiGraphics.renderOutline(nx - half - 1, ny - half - 1, (half + 1) * 2, (half + 1) * 2, isAllocated ? borderCol : 0xFF2B3548);
                int notch = isAllocated ? 0xFFFFFFFF : (isAvailable ? 0xFFE6C200 : 0xFF7B90B0);
                guiGraphics.fill(nx - 2, ny - half - 4, nx + 2, ny - half - 2, notch);
                guiGraphics.fill(nx - 2, ny + half + 2, nx + 2, ny + half + 4, notch);
                guiGraphics.fill(nx - half - 4, ny - 2, nx - half - 2, ny + 2, notch);
                guiGraphics.fill(nx + half + 2, ny - 2, nx + half + 4, ny + 2, notch);
            } else {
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

        // Branch & sub-theme labels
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
        guiGraphics.drawString(this.font, "Allocated: " + unlocked + " / " + this.totalSelectable, 18, 45, 0xFF9AA4B8, true);

        int lx = this.width - 102;
        guiGraphics.fill(lx, 10, this.width - 10, 74, 0xCC0D1016);
        guiGraphics.renderOutline(lx, 10, 92, 64, 0xFF3E4658);
        drawLegendRow(guiGraphics, lx + 8, 17, SkillTreeBranch.STR, "STR (Red)");
        drawLegendRow(guiGraphics, lx + 8, 31, SkillTreeBranch.AGI, "AGI (Yellow)");
        drawLegendRow(guiGraphics, lx + 8, 45, SkillTreeBranch.INT, "INT (Blue)");
        drawLegendRow(guiGraphics, lx + 8, 59, SkillTreeBranch.VIT, "VIT (Green)");

        guiGraphics.fill(8, this.height - 20, 272, this.height - 4, 0xAA0D1016);
        guiGraphics.drawString(this.font, "Drag: Pan  |  Scroll: Zoom  |  R: Reset  |  K: Close", 14, this.height - 16, 0xFFC5CDDD, true);

        // 5. Branch-colored Epic Fight–style tooltip
        if (hoveredNode != null) {
            drawEpicFightTooltip(guiGraphics, hoveredNode, allocated, mouseX, mouseY);
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private static int resolveBorderColor(PassiveNode node, boolean isHovered, boolean isAllocated, boolean isAvailable) {
        if (isHovered) return 0xFFFFFFFF;
        if (isAllocated) return node.getBranch().getColor();
        if (isAvailable) return 0xFFE6C200;
        return switch (node.getTier()) {
            case LARGE -> 0xFFB8963A;
            case MEDIUM -> 0xFF4F6B8E;
            default -> 0xFF3E4658;
        };
    }

    private void renderStoneBackground(GuiGraphics guiGraphics) {
        int tile = Math.max(16, Math.round(32 * Mth.clamp(this.zoom, 0.5F, 1.5F)));
        int startTileX = Mth.floor(-this.panX / tile) - 1;
        int startTileY = Mth.floor(-this.panY / tile) - 1;
        int cols = this.width / tile + 3;
        int rows = this.height / tile + 3;
        int offsetX = startTileX * tile + Math.round(this.panX);
        int offsetY = startTileY * tile + Math.round(this.panY);

        for (List<int[]> bucket : this.oreBuckets) {
            bucket.clear();
        }

        Matrix4f mat = guiGraphics.pose().last().pose();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, BG_STONE);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        for (int r = 0; r < rows; r++) {
            int ty = startTileY + r;
            float py = offsetY + r * tile;
            for (int c = 0; c < cols; c++) {
                int tx = startTileX + c;
                float px = offsetX + c * tile;
                int oreIdx = pickOreVeinIndex(tx, ty);
                float v = 0.40F + (tileHash(tx, ty, 71) & 0x0F) * 0.004F;
                if (oreIdx >= 0) {
                    this.oreBuckets[oreIdx].add(new int[]{ Math.round(px), Math.round(py), Math.round(v * 255.0F), Math.round((v + 0.02F) * 255.0F), Math.round((v + 0.06F) * 255.0F) });
                } else {
                    int cr = Math.min(255, Math.round(v * 255.0F));
                    int cg = Math.min(255, Math.round((v + 0.02F) * 255.0F));
                    int cb = Math.min(255, Math.round((v + 0.06F) * 255.0F));
                    bb.addVertex(mat, px, py + tile, 0.0F).setUv(0.0F, 1.0F).setColor(cr, cg, cb, 255);
                    bb.addVertex(mat, px + tile, py + tile, 0.0F).setUv(1.0F, 1.0F).setColor(cr, cg, cb, 255);
                    bb.addVertex(mat, px + tile, py, 0.0F).setUv(1.0F, 0.0F).setColor(cr, cg, cb, 255);
                    bb.addVertex(mat, px, py, 0.0F).setUv(0.0F, 0.0F).setColor(cr, cg, cb, 255);
                }
            }
        }
        BufferUploader.drawWithShader(bb.buildOrThrow());

        // Draw each ore type in a single batched GPU draw call (exact same shade as surrounding deepslate!)
        for (int i = 0; i < DEEPSLATE_ORES.length; i++) {
            List<int[]> bucket = this.oreBuckets[i];
            if (bucket.isEmpty()) continue;
            RenderSystem.setShaderTexture(0, DEEPSLATE_ORES[i]);
            BufferBuilder obb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int[] t : bucket) {
                float px = t[0];
                float py = t[1];
                int cr = Math.min(255, t[2]);
                int cg = Math.min(255, t[3]);
                int cb = Math.min(255, t[4]);
                obb.addVertex(mat, px, py + tile, 0.0F).setUv(0.0F, 1.0F).setColor(cr, cg, cb, 255);
                obb.addVertex(mat, px + tile, py + tile, 0.0F).setUv(1.0F, 1.0F).setColor(cr, cg, cb, 255);
                obb.addVertex(mat, px + tile, py, 0.0F).setUv(1.0F, 0.0F).setColor(cr, cg, cb, 255);
                obb.addVertex(mat, px, py, 0.0F).setUv(0.0F, 0.0F).setColor(cr, cg, cb, 255);
            }
            BufferUploader.drawWithShader(obb.buildOrThrow());
        }

        guiGraphics.fillGradient(0, 0, this.width, 64, 0x88000000, 0x00000000);
        guiGraphics.fillGradient(0, this.height - 64, this.width, this.height, 0x00000000, 0x88000000);
    }

    private void renderBatchedRedstoneWires(Matrix4f mat, Set<String> allocated, float pulse, float viewMinX, float viewMaxX, float viewMinY, float viewMaxY) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, REDSTONE_LINE);
        BufferBuilder lineBuf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        List<float[]> dots = new ArrayList<>(256);
        boolean hasLines = false;

        for (CachedEdge edge : this.cachedEdges) {
            float x0 = edge.a.getX();
            float y0 = edge.a.getY();
            float x1 = edge.b.getX();
            float y1 = edge.b.getY();
            // Frustum cull off-screen wires
            if (Math.max(x0, x1) < viewMinX || Math.min(x0, x1) > viewMaxX
                    || Math.max(y0, y1) < viewMinY || Math.min(y0, y1) > viewMaxY) {
                continue;
            }

            boolean both = allocated.contains(edge.a.getId()) && allocated.contains(edge.b.getId());
            boolean one = allocated.contains(edge.a.getId()) || allocated.contains(edge.b.getId());

            int r, g, b, a = 255;
            if (both) {
                int col = edge.crossBranch ? 0xFFF5D061 : edge.branch.getColor();
                r = Mth.clamp(Math.round(((col >> 16) & 0xFF) * pulse), 0, 255);
                g = Mth.clamp(Math.round(((col >> 8) & 0xFF) * pulse), 0, 255);
                b = Mth.clamp(Math.round((col & 0xFF) * pulse), 0, 255);
            } else if (one) {
                int col = edge.crossBranch ? 0xFFCBA64C : edge.branch.getColor();
                r = Math.round(((col >> 16) & 0xFF) * 0.58F);
                g = Math.round(((col >> 8) & 0xFF) * 0.58F);
                b = Math.round((col & 0xFF) * 0.58F);
            } else {
                r = edge.crossBranch ? 92 : 71;
                g = edge.crossBranch ? 84 : 74;
                b = edge.crossBranch ? 66 : 82;
                a = 224;
            }

            float dx = Math.abs(x1 - x0);
            float dy = Math.abs(y1 - y0);
            if (dx < 1.0F) {
                emitVerticalWire(lineBuf, mat, x0, Math.min(y0, y1), Math.max(y0, y1), r, g, b, a);
            } else if (dy < 1.0F) {
                emitHorizontalWire(lineBuf, mat, Math.min(x0, x1), Math.max(x0, x1), y0, r, g, b, a);
            } else if (dx >= dy) {
                float midX = (x0 + x1) * 0.5F;
                emitHorizontalWire(lineBuf, mat, Math.min(x0, midX), Math.max(x0, midX), y0, r, g, b, a);
                emitVerticalWire(lineBuf, mat, midX, Math.min(y0, y1), Math.max(y0, y1), r, g, b, a);
                emitHorizontalWire(lineBuf, mat, Math.min(midX, x1), Math.max(midX, x1), y1, r, g, b, a);
                dots.add(new float[]{ midX, y0, r, g, b, a });
                dots.add(new float[]{ midX, y1, r, g, b, a });
            } else {
                float midY = (y0 + y1) * 0.5F;
                emitVerticalWire(lineBuf, mat, x0, Math.min(y0, midY), Math.max(y0, midY), r, g, b, a);
                emitHorizontalWire(lineBuf, mat, Math.min(x0, x1), Math.max(x0, x1), midY, r, g, b, a);
                emitVerticalWire(lineBuf, mat, x1, Math.min(midY, y1), Math.max(midY, y1), r, g, b, a);
                dots.add(new float[]{ x0, midY, r, g, b, a });
                dots.add(new float[]{ x1, midY, r, g, b, a });
            }
            hasLines = true;
        }
        if (hasLines) {
            BufferUploader.drawWithShader(lineBuf.buildOrThrow());
        } else {
            lineBuf.build();
        }

        if (!dots.isEmpty()) {
            RenderSystem.setShaderTexture(0, REDSTONE_DOT);
            BufferBuilder dotBuf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            float h = WIRE_THICKNESS * 0.5F;
            for (float[] d : dots) {
                float cx = d[0], cy = d[1];
                int r = (int) d[2], g = (int) d[3], b = (int) d[4], a = (int) d[5];
                dotBuf.addVertex(mat, cx - h, cy + h, 0.0F).setUv(0.0F, 1.0F).setColor(r, g, b, a);
                dotBuf.addVertex(mat, cx + h, cy + h, 0.0F).setUv(1.0F, 1.0F).setColor(r, g, b, a);
                dotBuf.addVertex(mat, cx + h, cy - h, 0.0F).setUv(1.0F, 0.0F).setColor(r, g, b, a);
                dotBuf.addVertex(mat, cx - h, cy - h, 0.0F).setUv(0.0F, 0.0F).setColor(r, g, b, a);
            }
            BufferUploader.drawWithShader(dotBuf.buildOrThrow());
        }
    }

    private static void emitVerticalWire(BufferBuilder bb, Matrix4f mat, float x, float yMin, float yMax, int r, int g, int b, int a) {
        float h = WIRE_THICKNESS * 0.5F;
        for (float y = yMin; y < yMax; y += WIRE_THICKNESS) {
            float yEnd = Math.min(y + WIRE_THICKNESS, yMax);
            float vEnd = (yEnd - y) / WIRE_THICKNESS;
            bb.addVertex(mat, x - h, yEnd, 0.0F).setUv(0.0F, vEnd).setColor(r, g, b, a);
            bb.addVertex(mat, x + h, yEnd, 0.0F).setUv(1.0F, vEnd).setColor(r, g, b, a);
            bb.addVertex(mat, x + h, y, 0.0F).setUv(1.0F, 0.0F).setColor(r, g, b, a);
            bb.addVertex(mat, x - h, y, 0.0F).setUv(0.0F, 0.0F).setColor(r, g, b, a);
        }
    }

    private static void emitHorizontalWire(BufferBuilder bb, Matrix4f mat, float xMin, float xMax, float y, int r, int g, int b, int a) {
        float h = WIRE_THICKNESS * 0.5F;
        // Rotated UVs so vertical redstone_dust_line0 tiles cleanly horizontally inside one batch
        for (float x = xMin; x < xMax; x += WIRE_THICKNESS) {
            float xEnd = Math.min(x + WIRE_THICKNESS, xMax);
            float vEnd = (xEnd - x) / WIRE_THICKNESS;
            bb.addVertex(mat, x, y + h, 0.0F).setUv(0.0F, 0.0F).setColor(r, g, b, a);
            bb.addVertex(mat, xEnd, y + h, 0.0F).setUv(0.0F, vEnd).setColor(r, g, b, a);
            bb.addVertex(mat, xEnd, y - h, 0.0F).setUv(1.0F, vEnd).setColor(r, g, b, a);
            bb.addVertex(mat, x, y - h, 0.0F).setUv(1.0F, 0.0F).setColor(r, g, b, a);
        }
    }

    private static int pickOreVeinIndex(int tx, int ty) {
        int cellX = Math.floorDiv(tx, 6);
        int cellY = Math.floorDiv(ty, 6);
        int h = tileHash(cellX, cellY, 9137);
        if ((h & 0xFF) > 108) return -1;
        int cx = cellX * 6 + ((h >>> 8) & 3) + 1;
        int cy = cellY * 6 + ((h >>> 12) & 3) + 1;
        int dx = tx - cx;
        int dy = ty - cy;
        if (dx * dx + dy * dy > 2) return -1;
        if ((Math.abs(dx) + Math.abs(dy) >= 2) && (tileHash(tx, ty, 331) & 1) == 0) return -1;
        int roll = (h >>> 16) % 100;
        if (roll < 24) return 0; // Coal
        if (roll < 46) return 1; // Iron
        if (roll < 62) return 2; // Copper
        if (roll < 74) return 3; // Gold
        if (roll < 84) return 4; // Redstone
        if (roll < 91) return 5; // Lapis
        if (roll < 97) return 6; // Diamond
        return 7;                // Emerald
    }

    private static int tileHash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }

    private static void emitDiamond(BufferBuilder bb, Matrix4f mat, float cx, float cy, float r, int argb) {
        int a = (argb >>> 24) & 0xFF;
        int red = (argb >>> 16) & 0xFF;
        int gr = (argb >>> 8) & 0xFF;
        int bl = argb & 0xFF;
        bb.addVertex(mat, cx, cy - r, 0.0F).setColor(red, gr, bl, a);
        bb.addVertex(mat, cx - r, cy, 0.0F).setColor(red, gr, bl, a);
        bb.addVertex(mat, cx, cy + r, 0.0F).setColor(red, gr, bl, a);
        bb.addVertex(mat, cx + r, cy, 0.0F).setColor(red, gr, bl, a);
    }

    private static void drawOctagonFrame(GuiGraphics g, int cx, int cy, int r, int borderCol, int fillCol) {
        int cut = Math.max(3, r / 3);
        g.fill(cx - r + cut, cy - r, cx + r - cut, cy + r, borderCol);
        g.fill(cx - r, cy - r + cut, cx + r, cy + r - cut, borderCol);
        int ir = r - 2;
        int ic = Math.max(2, cut - 1);
        g.fill(cx - ir + ic, cy - ir, cx + ir - ic, cy + ir, fillCol);
        g.fill(cx - ir, cy - ir + ic, cx + ir, cy + ir - ic, fillCol);
    }

    private void drawEpicFightTooltip(GuiGraphics g, PassiveNode node, Set<String> allocated, int mouseX, int mouseY) {
        boolean isCore = PassiveSkillTree.START_NODE_ID.equals(node.getId());
        boolean isAlloc = allocated.contains(node.getId());
        boolean isAvail = PlayerSkillTreeData.canClientAllocate(node.getId());

        // Outer frame & header glow colored by BRANCH (STR=Red, VIT=Green, AGI=Yellow, INT=Blue, CORE=Gold)!
        int branchColor = node.getBranch().getColor();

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
        int branchW = this.font.width(node.getBranch().getDisplayName() + " Branch") + 28;
        int statW = statLine != null ? this.font.width(statLine) + 18 : 0;
        int statusW = Math.round(this.font.width(statusText) * 0.78F) + 18;

        int cardW = Math.max(150, Math.max(Math.max(titleW, branchW), Math.max(statW, statusW)));
        int cardH = statLine != null ? 64 : 50;

        int tx = mouseX + 14;
        int ty = mouseY - 12;
        if (tx + cardW + 6 > this.width) tx = mouseX - cardW - 14;
        if (ty + cardH + 6 > this.height) ty = this.height - cardH - 6;
        if (tx < 6) tx = 6;
        if (ty < 6) ty = 6;

        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 400.0F);

        // Soft drop shadow + dark obsidian backing tinted subtly by branch
        g.fill(tx + 2, ty + 2, tx + cardW + 3, ty + cardH + 3, 0x99000000);
        g.fill(tx, ty, tx + cardW, ty + cardH, 0xF20B0D14);
        int headerTint = (0x48 << 24) | (branchColor & 0x00FFFFFF);
        g.fillGradient(tx + 1, ty + 1, tx + cardW - 1, ty + 22, headerTint, 0x00000000);

        // Double branch-colored border + corner gems
        g.renderOutline(tx - 1, ty - 1, cardW + 2, cardH + 2, 0xFF06070A);
        g.renderOutline(tx, ty, cardW, cardH, branchColor);
        g.fill(tx, ty, tx + 3, ty + 3, branchColor);
        g.fill(tx + cardW - 3, ty, tx + cardW, ty + 3, branchColor);
        g.fill(tx, ty + cardH - 3, tx + 3, ty + cardH, branchColor);
        g.fill(tx + cardW - 3, ty + cardH - 3, tx + cardW, ty + cardH, branchColor);

        // Title in branch color + Rarity Pill in tier color
        g.drawString(this.font, node.getName(), tx + 7, ty + 7, branchColor, true);
        int pillX = tx + cardW - pillW - 6;
        g.fill(pillX, ty + 6, pillX + pillW, ty + 16, (0x44 << 24) | (tierColor & 0x00FFFFFF));
        g.renderOutline(pillX, ty + 6, pillW, 10, tierColor);
        g.pose().pushPose();
        g.pose().translate(pillX + 4, ty + 8, 0.0F);
        g.pose().scale(0.68F, 0.68F, 1.0F);
        g.drawString(this.font, tierLabel, 0, 0, tierColor, true);
        g.pose().popPose();

        // Divider tinted softly with branch color
        g.fill(tx + 6, ty + 20, tx + cardW - 6, ty + 21, (0x66 << 24) | (branchColor & 0x00FFFFFF));

        // Branch badge
        g.fill(tx + 7, ty + 26, tx + 13, ty + 32, branchColor);
        g.drawString(this.font, node.getBranch().getDisplayName() + " Branch", tx + 17, ty + 25, 0xFFD8E0F0, true);

        // Stat line tinted bright branch color
        int footerY = ty + 38;
        if (statLine != null) {
            int br = Math.min(255, ((branchColor >> 16) & 0xFF) + 70);
            int bg = Math.min(255, ((branchColor >> 8) & 0xFF) + 70);
            int bb = Math.min(255, (branchColor & 0xFF) + 70);
            int brightBranch = (0xFF << 24) | (br << 16) | (bg << 8) | bb;
            g.drawString(this.font, statLine, tx + 7, ty + 37, brightBranch, true);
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

    private static void drawRadialAura(Matrix4f mat, float cx, float cy, float radius, float r, float gr, float b, float centerAlpha) {
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        bb.addVertex(mat, cx, cy, 0.0F).setColor(r, gr, b, centerAlpha);
        int segs = 20;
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
