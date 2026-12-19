package yesman.epicfight.client.renderer.bbmodel;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import yesman.epicfight.main.EpicFightMod;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Full Blockbench v4 & v5 (.bbmodel) loader, bone-hierarchy keyframe animator, and two-pass renderer:
 * - Reads Blockbench v5.0 top-level `groups[]` metadata (name, origin, rotation, visibility)
 * - Skips invisible bones & `hitbox` helper cubes automatically
 * - Per-texture `uv_width` / `uv_height` normalization & full UV rotation / flipped-UV support
 * - Smooth `catmullrom`, `linear`, and `step` keyframe interpolation
 * - Two-pass split texture rendering:
 *     Pass 1: opaque pixels (alpha == 255) via `entityCutoutNoCull` (depthWrite=true, zero see-through!)
 *     Pass 2: semi-transparent pixels (1..254) via `entityTranslucentEmissive` (soft fullbright glow!)
 */
public final class BbModel {
    private static final Map<ResourceLocation, BbModel> CACHE = new ConcurrentHashMap<>();
    private static final BbModel EMPTY = new BbModel(List.of(), Map.of(), List.of(), Map.of());

    private final List<TexEntry> textures;
    private final Map<String, Cube> cubes;
    private final List<Node> roots;
    private final Map<String, Animation> animations;

    private BbModel(List<TexEntry> textures, Map<String, Cube> cubes, List<Node> roots, Map<String, Animation> animations) {
        this.textures = textures;
        this.cubes = cubes;
        this.roots = roots;
        this.animations = animations;
    }

    public static BbModel getOrLoad(ResourceLocation location) {
        return CACHE.computeIfAbsent(location, BbModel::load);
    }

    public boolean isEmpty() {
        return this.cubes.isEmpty() || this.textures.isEmpty();
    }

    public float getAnimationLength(String name) {
        Animation a = this.animations.get(name);
        return a != null ? a.length : 0.0F;
    }

    public void render(PoseStack poseStack, MultiBufferSource buffer, String animName, float timeSec, float yawDeg, float scale) {
        if (this.isEmpty()) return;
        Animation anim = (animName != null && !animName.isEmpty()) ? this.animations.get(animName) : null;
        float t = timeSec;
        if (anim != null && anim.length > 0.001F) {
            if ("loop".equalsIgnoreCase(anim.loop)) {
                t = timeSec % anim.length;
            } else {
                t = Math.min(timeSec, anim.length);
            }
        }

        poseStack.pushPose();
        // Blockbench models face North (-Z); Minecraft player yaw=0 faces South (+Z)
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yawDeg));
        poseStack.scale(scale, scale, scale);

        // Pass 1: Opaque / cutout pass (depthMask=true so solid bells/wings/crosses never look see-through!)
        for (Node root : this.roots) {
            renderNode(poseStack, buffer, root, anim, t, false);
        }
        if (buffer instanceof MultiBufferSource.BufferSource bs) {
            bs.endBatch();
        }
        // Pass 2: Soft translucent emissive glow pass (depthMask=false)
        for (Node root : this.roots) {
            renderNode(poseStack, buffer, root, anim, t, true);
        }

        poseStack.popPose();
    }

    private void renderNode(PoseStack ps, MultiBufferSource buffer, Node node, Animation anim, float timeSec, boolean glowPass) {
        if (!node.visible) return;
        if (node.name != null && node.name.equalsIgnoreCase("hitbox")) return;

        ps.pushPose();
        ps.translate(node.origin[0] / 16.0F, node.origin[1] / 16.0F, node.origin[2] / 16.0F);

        float tx = 0.0F, ty = 0.0F, tz = 0.0F;
        float rx = node.rotation[0], ry = node.rotation[1], rz = node.rotation[2];
        float sx = 1.0F, sy = 1.0F, sz = 1.0F;

        if (anim != null) {
            BoneTrack track = anim.tracksByUuid.get(node.uuid);
            if (track == null && node.name != null && !node.name.isEmpty()) {
                track = anim.tracksByName.get(node.name);
            }
            if (track != null) {
                if (!track.position.isEmpty()) {
                    float[] p = sample(track.position, timeSec);
                    tx = -p[0] / 16.0F;
                    ty = p[1] / 16.0F;
                    tz = p[2] / 16.0F;
                }
                if (!track.rotation.isEmpty()) {
                    float[] r = sample(track.rotation, timeSec);
                    rx += r[0];
                    ry += r[1];
                    rz += r[2];
                }
                if (!track.scale.isEmpty()) {
                    float[] s = sample(track.scale, timeSec);
                    sx = s[0];
                    sy = s[1];
                    sz = s[2];
                }
            }
        }

        if (Math.abs(sx) < 0.001F || Math.abs(sy) < 0.001F || Math.abs(sz) < 0.001F) {
            ps.popPose();
            return;
        }

        if (tx != 0.0F || ty != 0.0F || tz != 0.0F) {
            ps.translate(tx, ty, tz);
        }
        // Standard Blockbench right-handed Z -> Y -> X Euler order
        if (rz != 0.0F) ps.mulPose(Axis.ZP.rotationDegrees(rz));
        if (ry != 0.0F) ps.mulPose(Axis.YP.rotationDegrees(ry));
        if (rx != 0.0F) ps.mulPose(Axis.XP.rotationDegrees(rx));
        if (sx != 1.0F || sy != 1.0F || sz != 1.0F) {
            ps.scale(sx, sy, sz);
        }

        ps.translate(-node.origin[0] / 16.0F, -node.origin[1] / 16.0F, -node.origin[2] / 16.0F);

        for (String cubeUuid : node.cubeUuids) {
            Cube cube = this.cubes.get(cubeUuid);
            if (cube != null) {
                renderCube(ps, buffer, cube, glowPass);
            }
        }
        for (Node child : node.children) {
            renderNode(ps, buffer, child, anim, timeSec, glowPass);
        }
        ps.popPose();
    }

    private void renderCube(PoseStack ps, MultiBufferSource buffer, Cube cube, boolean glowPass) {
        if (!cube.visible) return;
        ps.pushPose();
        if (cube.hasRotation) {
            ps.translate(cube.origin[0] / 16.0F, cube.origin[1] / 16.0F, cube.origin[2] / 16.0F);
            if (cube.rotation[2] != 0.0F) ps.mulPose(Axis.ZP.rotationDegrees(cube.rotation[2]));
            if (cube.rotation[1] != 0.0F) ps.mulPose(Axis.YP.rotationDegrees(cube.rotation[1]));
            if (cube.rotation[0] != 0.0F) ps.mulPose(Axis.XP.rotationDegrees(cube.rotation[0]));
            ps.translate(-cube.origin[0] / 16.0F, -cube.origin[1] / 16.0F, -cube.origin[2] / 16.0F);
        }

        float x0 = cube.from[0] / 16.0F;
        float y0 = cube.from[1] / 16.0F;
        float z0 = cube.from[2] / 16.0F;
        float x1 = cube.to[0] / 16.0F;
        float y1 = cube.to[1] / 16.0F;
        float z1 = cube.to[2] / 16.0F;

        boolean flatX = Math.abs(x1 - x0) < 0.002F;
        boolean flatY = Math.abs(y1 - y0) < 0.002F;
        boolean flatZ = Math.abs(z1 - z0) < 0.002F;
        // Deterministic tiny bias per cube instance prevents Z-fighting on overlapping layered planes
        float bias = cube.depthBias;

        PoseStack.Pose pose = ps.last();
        Matrix4f mat = pose.pose();

        for (Face face : cube.faces) {
            if (face.texIdx < 0 || face.texIdx >= this.textures.size()) continue;
            if (Math.abs(face.u1 - face.u0) < 0.001F || Math.abs(face.v1 - face.v0) < 0.001F) continue;

            // Both RenderTypes are NO_CULL (double-sided); drawing both faces of a flat plane causes severe Z-fighting!
            if (flatX && face.dir != Dir.EAST) continue;
            if (flatY && face.dir != Dir.UP) continue;
            if (flatZ && face.dir != Dir.SOUTH) continue;

            TexEntry tex = this.textures.get(face.texIdx);
            ResourceLocation loc = glowPass ? tex.glowLoc : tex.opaqueLoc;
            if (loc == null) continue;

            RenderType rt = glowPass
                    ? RenderType.entityTranslucentEmissive(loc)
                    : RenderType.entityCutoutNoCull(loc);
            VertexConsumer vc = buffer.getBuffer(rt);

            float u0 = face.u0 / tex.uvW;
            float v0 = face.v0 / tex.uvH;
            float u1 = face.u1 / tex.uvW;
            float v1 = face.v1 / tex.uvH;

            float[][] uvs = switch (face.rotation) {
                case 90 -> new float[][]{{u0, v1}, {u0, v0}, {u1, v0}, {u1, v1}};
                case 180 -> new float[][]{{u1, v1}, {u0, v1}, {u0, v0}, {u1, v0}};
                case 270 -> new float[][]{{u1, v0}, {u1, v1}, {u0, v1}, {u0, v0}};
                default -> new float[][]{{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
            };

            switch (face.dir) {
                case NORTH -> quad(vc, mat, pose, x1, y1, z0 - bias, x0, y1, z0 - bias, x0, y0, z0 - bias, x1, y0, z0 - bias, uvs, 0, 0, -1);
                case SOUTH -> quad(vc, mat, pose, x0, y1, z1 + bias, x1, y1, z1 + bias, x1, y0, z1 + bias, x0, y0, z1 + bias, uvs, 0, 0, 1);
                case WEST  -> quad(vc, mat, pose, x0 - bias, y1, z0, x0 - bias, y1, z1, x0 - bias, y0, z1, x0 - bias, y0, z0, uvs, -1, 0, 0);
                case EAST  -> quad(vc, mat, pose, x1 + bias, y1, z1, x1 + bias, y1, z0, x1 + bias, y0, z0, x1 + bias, y0, z1, uvs, 1, 0, 0);
                case UP    -> quad(vc, mat, pose, x0, y1 + bias, z0, x1, y1 + bias, z0, x1, y1 + bias, z1, x0, y1 + bias, z1, uvs, 0, 1, 0);
                case DOWN  -> quad(vc, mat, pose, x0, y0 - bias, z1, x1, y0 - bias, z1, x1, y0 - bias, z0, x0, y0 - bias, z0, uvs, 0, -1, 0);
            }
        }
        ps.popPose();
    }

    private static void quad(VertexConsumer vc, Matrix4f mat, PoseStack.Pose pose,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float[][] uvs, float nx, float ny, float nz) {
        Vector3f n = pose.transformNormal(nx, ny, nz, new Vector3f());
        vc.addVertex(mat, x0, y0, z0).setColor(255, 255, 255, 255).setUv(uvs[0][0], uvs[0][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(n.x, n.y, n.z);
        vc.addVertex(mat, x1, y1, z1).setColor(255, 255, 255, 255).setUv(uvs[1][0], uvs[1][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(n.x, n.y, n.z);
        vc.addVertex(mat, x2, y2, z2).setColor(255, 255, 255, 255).setUv(uvs[2][0], uvs[2][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(n.x, n.y, n.z);
        vc.addVertex(mat, x3, y3, z3).setColor(255, 255, 255, 255).setUv(uvs[3][0], uvs[3][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(n.x, n.y, n.z);
    }

    /** Supports `step`, `linear`, and smooth `catmullrom` spline interpolation. */
    private static float[] sample(List<Keyframe> keys, float t) {
        int n = keys.size();
        if (n == 1 || t <= keys.get(0).time) return keys.get(0).val;
        if (t >= keys.get(n - 1).time) return keys.get(n - 1).val;

        for (int i = 0; i < n - 1; i++) {
            Keyframe k1 = keys.get(i);
            Keyframe k2 = keys.get(i + 1);
            if (t >= k1.time && t <= k2.time) {
                if ("step".equalsIgnoreCase(k1.interp) || k2.time <= k1.time) {
                    return k1.val;
                }
                float f = (t - k1.time) / (k2.time - k1.time);
                if ("catmullrom".equalsIgnoreCase(k1.interp) || "catmullrom".equalsIgnoreCase(k2.interp)) {
                    float[] p0 = keys.get(Math.max(0, i - 1)).val;
                    float[] p1 = k1.val;
                    float[] p2 = k2.val;
                    float[] p3 = keys.get(Math.min(n - 1, i + 2)).val;
                    return new float[]{
                            catmullRom(p0[0], p1[0], p2[0], p3[0], f),
                            catmullRom(p0[1], p1[1], p2[1], p3[1], f),
                            catmullRom(p0[2], p1[2], p2[2], p3[2], f)
                    };
                }
                return new float[]{
                        k1.val[0] + (k2.val[0] - k1.val[0]) * f,
                        k1.val[1] + (k2.val[1] - k1.val[1]) * f,
                        k1.val[2] + (k2.val[2] - k1.val[2]) * f
                };
            }
        }
        return keys.get(n - 1).val;
    }

    private static float catmullRom(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t;
        float t3 = t2 * t;
        return 0.5F * ((2.0F * p1)
                + (-p0 + p2) * t
                + (2.0F * p0 - 5.0F * p1 + 4.0F * p2 - p3) * t2
                + (-p0 + 3.0F * p1 - 3.0F * p2 + p3) * t3);
    }

    // ==================== LOADER (v4 + v5.0) ====================

    private static BbModel load(ResourceLocation location) {
        try {
            Optional<Resource> opt = Minecraft.getInstance().getResourceManager().getResource(location);
            if (opt.isEmpty()) return EMPTY;

            JsonObject root;
            try (InputStream is = opt.get().open(); InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                root = JsonParser.parseReader(reader).getAsJsonObject();
            }

            float defaultUvW = 16.0F, defaultUvH = 16.0F;
            if (root.has("resolution") && root.get("resolution").isJsonObject()) {
                JsonObject res = root.getAsJsonObject("resolution");
                defaultUvW = Math.max(1.0F, getFloat(res, "width", 16.0F));
                defaultUvH = Math.max(1.0F, getFloat(res, "height", 16.0F));
            }

            // 1. Load textures & split into opaque (depthWrite=true) + glow (soft alpha) layers
            List<TexEntry> texEntries = new ArrayList<>();
            if (root.has("textures") && root.get("textures").isJsonArray()) {
                JsonArray tArr = root.getAsJsonArray("textures");
                String safePath = location.getPath().replaceAll("[^a-z0-9_]", "_");
                for (int i = 0; i < tArr.size(); i++) {
                    JsonObject tobj = tArr.get(i).getAsJsonObject();
                    float uvW = Math.max(1.0F, getFloat(tobj, "uv_width", defaultUvW));
                    float uvH = Math.max(1.0F, getFloat(tobj, "uv_height", defaultUvH));
                    String src = tobj.has("source") ? tobj.get("source").getAsString() : "";
                    if (src.startsWith("data:image/png;base64,")) {
                        byte[] bytes = Base64.getDecoder().decode(src.substring("data:image/png;base64,".length()));
                        NativeImage full = NativeImage.read(new ByteArrayInputStream(bytes));
                        int w = full.getWidth();
                        int h = full.getHeight();
                        NativeImage opaqueImg = new NativeImage(w, h, false);
                        NativeImage glowImg = new NativeImage(w, h, false);
                        boolean hasOpaque = false;
                        boolean hasGlow = false;
                        for (int y = 0; y < h; y++) {
                            for (int x = 0; x < w; x++) {
                                int abgr = full.getPixelRGBA(x, y);
                                int a = (abgr >>> 24) & 0xFF;
                                if (a >= 245) {
                                    opaqueImg.setPixelRGBA(x, y, abgr);
                                    glowImg.setPixelRGBA(x, y, 0);
                                    hasOpaque = true;
                                } else if (a > 0) {
                                    opaqueImg.setPixelRGBA(x, y, 0);
                                    glowImg.setPixelRGBA(x, y, abgr);
                                    hasGlow = true;
                                } else {
                                    opaqueImg.setPixelRGBA(x, y, 0);
                                    glowImg.setPixelRGBA(x, y, 0);
                                }
                            }
                        }
                        full.close();
                        ResourceLocation opaqueLoc = null;
                        ResourceLocation glowLoc = null;
                        if (hasOpaque) {
                            opaqueLoc = EpicFightMod.identifier("bbmodel_tex/" + safePath + "_" + i + "_op");
                            Minecraft.getInstance().getTextureManager().register(opaqueLoc, new DynamicTexture(opaqueImg));
                        } else {
                            opaqueImg.close();
                        }
                        if (hasGlow) {
                            glowLoc = EpicFightMod.identifier("bbmodel_tex/" + safePath + "_" + i + "_gl");
                            Minecraft.getInstance().getTextureManager().register(glowLoc, new DynamicTexture(glowImg));
                        } else {
                            glowImg.close();
                        }
                        texEntries.add(new TexEntry(opaqueLoc, glowLoc, uvW, uvH));
                    } else {
                        texEntries.add(new TexEntry(EpicFightMod.identifier("textures/common/white.png"), null, uvW, uvH));
                    }
                }
            }

            // 2. Read Blockbench v5.0 top-level `groups[]` metadata (CRITICAL for origins/rotations/names!)
            Map<String, GroupMeta> groupMap = new HashMap<>();
            if (root.has("groups") && root.get("groups").isJsonArray()) {
                for (JsonElement ge : root.getAsJsonArray("groups")) {
                    if (!ge.isJsonObject()) continue;
                    JsonObject go = ge.getAsJsonObject();
                    String uuid = go.has("uuid") ? go.get("uuid").getAsString() : "";
                    String name = go.has("name") ? go.get("name").getAsString() : "";
                    float[] origin = go.has("origin") ? getVec3(go, "origin", 0.0F) : new float[]{0, 0, 0};
                    float[] rot = go.has("rotation") ? getVec3(go, "rotation", 0.0F) : new float[]{0, 0, 0};
                    boolean vis = !go.has("visibility") || go.get("visibility").getAsBoolean();
                    if (!uuid.isEmpty()) {
                        groupMap.put(uuid, new GroupMeta(name, origin, rot, vis));
                    }
                }
            }

            // 3. Load cube elements (with deterministic tiny depthBias per cube to eliminate Z-fighting)
            Map<String, Cube> cubes = new HashMap<>();
            if (root.has("elements") && root.get("elements").isJsonArray()) {
                int cubeCounter = 0;
                for (JsonElement je : root.getAsJsonArray("elements")) {
                    JsonObject eo = je.getAsJsonObject();
                    String type = eo.has("type") ? eo.get("type").getAsString() : "cube";
                    if (!"cube".equals(type) || !eo.has("from") || !eo.has("to")) continue;
                    String uuid = eo.get("uuid").getAsString();
                    float[] from = getVec3(eo, "from", 0.0F);
                    float[] to = getVec3(eo, "to", 0.0F);
                    float[] origin = eo.has("origin") ? getVec3(eo, "origin", 0.0F) : new float[]{0, 0, 0};
                    float[] rot = eo.has("rotation") ? getVec3(eo, "rotation", 0.0F) : new float[]{0, 0, 0};
                    boolean visible = !eo.has("visibility") || eo.get("visibility").getAsBoolean();
                    List<Face> faces = new ArrayList<>();
                    if (eo.has("faces") && eo.get("faces").isJsonObject()) {
                        JsonObject fo = eo.getAsJsonObject("faces");
                        for (Dir d : Dir.values()) {
                            String key = d.name().toLowerCase();
                            if (!fo.has(key) || !fo.get(key).isJsonObject()) continue;
                            JsonObject fobj = fo.getAsJsonObject(key);
                            if (!fobj.has("texture") || fobj.get("texture").isJsonNull()) continue;
                            int tIdx = fobj.get("texture").getAsInt();
                            JsonArray uvArr = fobj.getAsJsonArray("uv");
                            faces.add(new Face(d, tIdx,
                                    uvArr.get(0).getAsFloat(),
                                    uvArr.get(1).getAsFloat(),
                                    uvArr.get(2).getAsFloat(),
                                    uvArr.get(3).getAsFloat(),
                                    fobj.has("rotation") ? fobj.get("rotation").getAsInt() : 0));
                        }
                    }
                    float bias = (cubeCounter++ % 32) * 0.00045F;
                    cubes.put(uuid, new Cube(from, to, origin, rot, visible, bias, faces));
                }
            }

            // 4. Build recursive outliner tree merging `groups[]` metadata
            List<Node> roots = new ArrayList<>();
            if (root.has("outliner") && root.get("outliner").isJsonArray()) {
                for (JsonElement je : root.getAsJsonArray("outliner")) {
                    if (je.isJsonPrimitive()) {
                        String cubeId = je.getAsString();
                        Node wrapper = new Node(cubeId, cubeId, new float[]{0, 0, 0}, new float[]{0, 0, 0}, true);
                        wrapper.cubeUuids.add(cubeId);
                        roots.add(wrapper);
                    } else if (je.isJsonObject()) {
                        roots.add(parseNode(je.getAsJsonObject(), groupMap));
                    }
                }
            }

            // 5. Parse animations & keyframe tracks
            Map<String, Animation> anims = new HashMap<>();
            if (root.has("animations") && root.get("animations").isJsonArray()) {
                for (JsonElement je : root.getAsJsonArray("animations")) {
                    JsonObject ao = je.getAsJsonObject();
                    String name = ao.has("name") ? ao.get("name").getAsString() : "";
                    float length = getFloat(ao, "length", 0.0F);
                    String loop = ao.has("loop") ? ao.get("loop").getAsString() : "once";
                    Animation anim = new Animation(length, loop);
                    if (ao.has("animators") && ao.get("animators").isJsonObject()) {
                        JsonObject animators = ao.getAsJsonObject("animators");
                        for (Map.Entry<String, JsonElement> entry : animators.entrySet()) {
                            if (!entry.getValue().isJsonObject()) continue;
                            String boneUuid = entry.getKey();
                            JsonObject bo = entry.getValue().getAsJsonObject();
                            String boneName = bo.has("name") ? bo.get("name").getAsString() : null;
                            BoneTrack track = new BoneTrack();
                            if (bo.has("keyframes") && bo.get("keyframes").isJsonArray()) {
                                for (JsonElement ke : bo.getAsJsonArray("keyframes")) {
                                    JsonObject ko = ke.getAsJsonObject();
                                    String ch = ko.has("channel") ? ko.get("channel").getAsString() : "";
                                    float kt = getFloat(ko, "time", 0.0F);
                                    String interp = ko.has("interpolation") ? ko.get("interpolation").getAsString() : "linear";
                                    if (!ko.has("data_points") || !ko.get("data_points").isJsonArray()) continue;
                                    JsonArray dps = ko.getAsJsonArray("data_points");
                                    if (dps.isEmpty()) continue;
                                    JsonObject dp = dps.get(0).getAsJsonObject();
                                    float defVal = "scale".equals(ch) ? 1.0F : 0.0F;
                                    Keyframe kf = new Keyframe(kt, new float[]{
                                            parseNum(dp, "x", defVal),
                                            parseNum(dp, "y", defVal),
                                            parseNum(dp, "z", defVal)
                                    }, interp);
                                    switch (ch) {
                                        case "position" -> track.position.add(kf);
                                        case "rotation" -> track.rotation.add(kf);
                                        case "scale" -> track.scale.add(kf);
                                        default -> {}
                                    }
                                }
                            }
                            track.position.sort(Comparator.comparingDouble(k -> k.time));
                            track.rotation.sort(Comparator.comparingDouble(k -> k.time));
                            track.scale.sort(Comparator.comparingDouble(k -> k.time));
                            anim.tracksByUuid.put(boneUuid, track);
                            if (boneName != null && !boneName.isEmpty()) {
                                anim.tracksByName.put(boneName, track);
                            }
                        }
                    }
                    anims.put(name, anim);
                }
            }

            return new BbModel(texEntries, cubes, roots, anims);
        } catch (Exception ex) {
            return EMPTY;
        }
    }

    private static Node parseNode(JsonObject obj, Map<String, GroupMeta> groupMap) {
        String uuid = obj.has("uuid") ? obj.get("uuid").getAsString() : "";
        GroupMeta meta = groupMap.get(uuid);
        // Prefer v5.0 `groups[]` metadata, fall back to v4 inline outliner fields
        String name = (meta != null && !meta.name.isEmpty()) ? meta.name : (obj.has("name") ? obj.get("name").getAsString() : "");
        float[] origin = (meta != null) ? meta.origin : (obj.has("origin") ? getVec3(obj, "origin", 0.0F) : new float[]{0, 0, 0});
        float[] rot = (meta != null) ? meta.rotation : (obj.has("rotation") ? getVec3(obj, "rotation", 0.0F) : new float[]{0, 0, 0});
        boolean visible = (meta != null) ? meta.visible : (!obj.has("visibility") || obj.get("visibility").getAsBoolean());

        Node node = new Node(uuid, name, origin, rot, visible);
        if (obj.has("children") && obj.get("children").isJsonArray()) {
            for (JsonElement ce : obj.getAsJsonArray("children")) {
                if (ce.isJsonPrimitive()) {
                    node.cubeUuids.add(ce.getAsString());
                } else if (ce.isJsonObject()) {
                    node.children.add(parseNode(ce.getAsJsonObject(), groupMap));
                }
            }
        }
        return node;
    }

    private static float getFloat(JsonObject obj, String key, float def) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) return def;
        return parseElementFloat(obj.get(key), def);
    }

    private static float parseNum(JsonObject obj, String key, float def) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) return def;
        return parseElementFloat(obj.get(key), def);
    }

    private static float parseElementFloat(JsonElement el, float def) {
        try {
            if (el.getAsJsonPrimitive().isNumber()) return el.getAsFloat();
            String s = el.getAsString().trim();
            return s.isEmpty() ? def : Float.parseFloat(s);
        } catch (Exception e) {
            return def;
        }
    }

    private static float[] getVec3(JsonObject obj, String key, float def) {
        if (!obj.has(key) || !obj.get(key).isJsonArray()) return new float[]{def, def, def};
        JsonArray a = obj.getAsJsonArray(key);
        return new float[]{
                a.size() > 0 ? parseElementFloat(a.get(0), def) : def,
                a.size() > 1 ? parseElementFloat(a.get(1), def) : def,
                a.size() > 2 ? parseElementFloat(a.get(2), def) : def
        };
    }

    private record TexEntry(ResourceLocation opaqueLoc, ResourceLocation glowLoc, float uvW, float uvH) {}

    private record GroupMeta(String name, float[] origin, float[] rotation, boolean visible) {}

    private enum Dir { NORTH, SOUTH, WEST, EAST, UP, DOWN }

    private record Face(Dir dir, int texIdx, float u0, float v0, float u1, float v1, int rotation) {}

    private static final class Cube {
        final float[] from, to, origin, rotation;
        final boolean hasRotation, visible;
        final float depthBias;
        final List<Face> faces;

        Cube(float[] from, float[] to, float[] origin, float[] rotation, boolean visible, float depthBias, List<Face> faces) {
            this.from = from;
            this.to = to;
            this.origin = origin;
            this.rotation = rotation;
            this.hasRotation = Math.abs(rotation[0]) > 0.01F || Math.abs(rotation[1]) > 0.01F || Math.abs(rotation[2]) > 0.01F;
            this.visible = visible;
            this.depthBias = depthBias;
            this.faces = faces;
        }
    }

    private static final class Node {
        final String uuid, name;
        final float[] origin, rotation;
        final boolean visible;
        final List<String> cubeUuids = new ArrayList<>();
        final List<Node> children = new ArrayList<>();

        Node(String uuid, String name, float[] origin, float[] rotation, boolean visible) {
            this.uuid = uuid;
            this.name = name;
            this.origin = origin;
            this.rotation = rotation;
            this.visible = visible;
        }
    }

    private record Keyframe(float time, float[] val, String interp) {}

    private static final class BoneTrack {
        final List<Keyframe> position = new ArrayList<>();
        final List<Keyframe> rotation = new ArrayList<>();
        final List<Keyframe> scale = new ArrayList<>();
    }

    private static final class Animation {
        final float length;
        final String loop;
        final Map<String, BoneTrack> tracksByUuid = new HashMap<>();
        final Map<String, BoneTrack> tracksByName = new HashMap<>();

        Animation(float length, String loop) {
            this.length = length;
            this.loop = loop;
        }
    }
}
