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
 * Native Blockbench (.bbmodel) loader, bone-hierarchy keyframe animator,
 * and fullbright emissive OpenGL renderer for ModelEngine-style VFX packs.
 */
public final class BbModel {
    private static final Map<ResourceLocation, BbModel> CACHE = new ConcurrentHashMap<>();
    private static final BbModel EMPTY = new BbModel(16.0F, 16.0F, List.of(), Map.of(), List.of(), Map.of());

    private final float resW;
    private final float resH;
    private final List<ResourceLocation> textures;
    private final Map<String, Cube> cubes;
    private final List<Node> roots;
    private final Map<String, Animation> animations;

    private BbModel(float resW, float resH, List<ResourceLocation> textures, Map<String, Cube> cubes, List<Node> roots, Map<String, Animation> animations) {
        this.resW = resW;
        this.resH = resH;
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
            } else if ("hold".equalsIgnoreCase(anim.loop)) {
                t = Math.min(timeSec, anim.length);
            } else {
                t = Math.min(timeSec, anim.length);
            }
        }

        poseStack.pushPose();
        // Rotate to match player facing (Blockbench north = -Z, Minecraft south = +Z)
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yawDeg));
        poseStack.scale(scale, scale, scale);

        for (Node root : this.roots) {
            renderNode(poseStack, buffer, root, anim, t);
        }
        poseStack.popPose();
    }

    private void renderNode(PoseStack ps, MultiBufferSource buffer, Node node, Animation anim, float timeSec) {
        ps.pushPose();

        // Base pivot translation
        ps.translate(node.origin[0] / 16.0F, node.origin[1] / 16.0F, node.origin[2] / 16.0F);

        float tx = 0.0F, ty = 0.0F, tz = 0.0F;
        float rx = node.rotation[0], ry = node.rotation[1], rz = node.rotation[2];
        float sx = 1.0F, sy = 1.0F, sz = 1.0F;

        if (anim != null) {
            BoneTrack track = anim.tracksByUuid.get(node.uuid);
            if (track == null && node.name != null) {
                track = anim.tracksByName.get(node.name);
            }
            if (track != null) {
                if (!track.position.isEmpty()) {
                    float[] p = sample(track.position, timeSec);
                    // Blockbench position X is mirrored relative to world bone space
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

        // ModelEngine hides unused sub-models/bones by scaling to 0
        if (Math.abs(sx) < 0.001F || Math.abs(sy) < 0.001F || Math.abs(sz) < 0.001F) {
            ps.popPose();
            return;
        }

        if (tx != 0.0F || ty != 0.0F || tz != 0.0F) {
            ps.translate(tx, ty, tz);
        }
        // Standard Blockbench Z -> Y -> X Euler order with Blockbench->MC sign convention
        if (rz != 0.0F) ps.mulPose(Axis.ZP.rotationDegrees(rz));
        if (ry != 0.0F) ps.mulPose(Axis.YP.rotationDegrees(-ry));
        if (rx != 0.0F) ps.mulPose(Axis.XP.rotationDegrees(-rx));
        if (sx != 1.0F || sy != 1.0F || sz != 1.0F) {
            ps.scale(sx, sy, sz);
        }

        ps.translate(-node.origin[0] / 16.0F, -node.origin[1] / 16.0F, -node.origin[2] / 16.0F);

        for (String cubeUuid : node.cubeUuids) {
            Cube cube = this.cubes.get(cubeUuid);
            if (cube != null) {
                renderCube(ps, buffer, cube);
            }
        }
        for (Node child : node.children) {
            renderNode(ps, buffer, child, anim, timeSec);
        }
        ps.popPose();
    }

    private void renderCube(PoseStack ps, MultiBufferSource buffer, Cube cube) {
        if (!cube.visible) return;
        ps.pushPose();
        if (cube.hasRotation) {
            ps.translate(cube.origin[0] / 16.0F, cube.origin[1] / 16.0F, cube.origin[2] / 16.0F);
            if (cube.rotation[2] != 0.0F) ps.mulPose(Axis.ZP.rotationDegrees(cube.rotation[2]));
            if (cube.rotation[1] != 0.0F) ps.mulPose(Axis.YP.rotationDegrees(-cube.rotation[1]));
            if (cube.rotation[0] != 0.0F) ps.mulPose(Axis.XP.rotationDegrees(-cube.rotation[0]));
            ps.translate(-cube.origin[0] / 16.0F, -cube.origin[1] / 16.0F, -cube.origin[2] / 16.0F);
        }

        float x0 = cube.from[0] / 16.0F;
        float y0 = cube.from[1] / 16.0F;
        float z0 = cube.from[2] / 16.0F;
        float x1 = cube.to[0] / 16.0F;
        float y1 = cube.to[1] / 16.0F;
        float z1 = cube.to[2] / 16.0F;

        PoseStack.Pose pose = ps.last();
        Matrix4f mat = pose.pose();

        for (Face face : cube.faces) {
            if (face.texIdx < 0 || face.texIdx >= this.textures.size()) continue;
            if (Math.abs(face.u1 - face.u0) < 0.001F || Math.abs(face.v1 - face.v0) < 0.001F) continue;
            ResourceLocation texLoc = this.textures.get(face.texIdx);
            VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(texLoc));

            float u0 = face.u0 / this.resW;
            float v0 = face.v0 / this.resH;
            float u1 = face.u1 / this.resW;
            float v1 = face.v1 / this.resH;

            float[][] uvs = switch (face.rotation) {
                case 90 -> new float[][]{{u0, v1}, {u0, v0}, {u1, v0}, {u1, v1}};
                case 180 -> new float[][]{{u1, v1}, {u0, v1}, {u0, v0}, {u1, v0}};
                case 270 -> new float[][]{{u1, v0}, {u1, v1}, {u0, v1}, {u0, v0}};
                default -> new float[][]{{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
            };

            switch (face.dir) {
                case NORTH -> quad(vc, mat, pose, x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0, uvs, 0, 0, -1);
                case SOUTH -> quad(vc, mat, pose, x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1, uvs, 0, 0, 1);
                case WEST  -> quad(vc, mat, pose, x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0, uvs, -1, 0, 0);
                case EAST  -> quad(vc, mat, pose, x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1, uvs, 1, 0, 0);
                case UP    -> quad(vc, mat, pose, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, uvs, 0, 1, 0);
                case DOWN  -> quad(vc, mat, pose, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, uvs, 0, -1, 0);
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

    private static float[] sample(List<Keyframe> keys, float t) {
        if (keys.size() == 1 || t <= keys.get(0).time) {
            return keys.get(0).val;
        }
        Keyframe last = keys.get(keys.size() - 1);
        if (t >= last.time) {
            return last.val;
        }
        for (int i = 0; i < keys.size() - 1; i++) {
            Keyframe a = keys.get(i);
            Keyframe b = keys.get(i + 1);
            if (t >= a.time && t <= b.time) {
                if ("step".equalsIgnoreCase(a.interp) || b.time <= a.time) {
                    return a.val;
                }
                float f = (t - a.time) / (b.time - a.time);
                return new float[]{
                        a.val[0] + (b.val[0] - a.val[0]) * f,
                        a.val[1] + (b.val[1] - a.val[1]) * f,
                        a.val[2] + (b.val[2] - a.val[2]) * f
                };
            }
        }
        return last.val;
    }

    // ==================== LOADER ====================

    private static BbModel load(ResourceLocation location) {
        try {
            Optional<Resource> opt = Minecraft.getInstance().getResourceManager().getResource(location);
            if (opt.isEmpty()) {
                return EMPTY;
            }
            JsonObject root;
            try (InputStream is = opt.get().open(); InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                root = JsonParser.parseReader(reader).getAsJsonObject();
            }

            float resW = 16.0F, resH = 16.0F;
            if (root.has("resolution") && root.get("resolution").isJsonObject()) {
                JsonObject res = root.getAsJsonObject("resolution");
                resW = Math.max(1.0F, getFloat(res, "width", 16.0F));
                resH = Math.max(1.0F, getFloat(res, "height", 16.0F));
            }

            // Load embedded base64 PNG textures into DynamicTexture
            List<ResourceLocation> texLocs = new ArrayList<>();
            if (root.has("textures") && root.get("textures").isJsonArray()) {
                JsonArray tArr = root.getAsJsonArray("textures");
                String safePath = location.getPath().replaceAll("[^a-z0-9_]", "_");
                for (int i = 0; i < tArr.size(); i++) {
                    JsonObject tobj = tArr.get(i).getAsJsonObject();
                    String src = tobj.has("source") ? tobj.get("source").getAsString() : "";
                    if (src.startsWith("data:image/png;base64,")) {
                        byte[] bytes = Base64.getDecoder().decode(src.substring("data:image/png;base64,".length()));
                        NativeImage img = NativeImage.read(new ByteArrayInputStream(bytes));
                        DynamicTexture dyn = new DynamicTexture(img);
                        ResourceLocation rl = EpicFightMod.identifier("bbmodel_tex/" + safePath + "_" + i);
                        Minecraft.getInstance().getTextureManager().register(rl, dyn);
                        texLocs.add(rl);
                    } else {
                        texLocs.add(EpicFightMod.identifier("textures/common/white.png"));
                    }
                }
            }

            // Load cube elements
            Map<String, Cube> cubes = new HashMap<>();
            if (root.has("elements") && root.get("elements").isJsonArray()) {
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
                            float u0 = uvArr.get(0).getAsFloat();
                            float v0 = uvArr.get(1).getAsFloat();
                            float u1 = uvArr.get(2).getAsFloat();
                            float v1 = uvArr.get(3).getAsFloat();
                            int fRot = fobj.has("rotation") ? fobj.get("rotation").getAsInt() : 0;
                            faces.add(new Face(d, tIdx, u0, v0, u1, v1, fRot));
                        }
                    }
                    cubes.put(uuid, new Cube(from, to, origin, rot, visible, faces));
                }
            }

            // Build recursive bone outliner tree
            List<Node> roots = new ArrayList<>();
            if (root.has("outliner") && root.get("outliner").isJsonArray()) {
                for (JsonElement je : root.getAsJsonArray("outliner")) {
                    if (je.isJsonPrimitive()) {
                        String cubeId = je.getAsString();
                        Node wrapper = new Node(cubeId, cubeId, new float[]{0, 0, 0}, new float[]{0, 0, 0});
                        wrapper.cubeUuids.add(cubeId);
                        roots.add(wrapper);
                    } else if (je.isJsonObject()) {
                        roots.add(parseNode(je.getAsJsonObject()));
                    }
                }
            }

            // Parse animations & keyframe tracks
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
                                    float x = parseNum(dp, "x", defVal);
                                    float y = parseNum(dp, "y", defVal);
                                    float z = parseNum(dp, "z", defVal);
                                    Keyframe kf = new Keyframe(kt, new float[]{x, y, z}, interp);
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

            return new BbModel(resW, resH, texLocs, cubes, roots, anims);
        } catch (Exception ex) {
            return EMPTY;
        }
    }

    private static Node parseNode(JsonObject obj) {
        String uuid = obj.has("uuid") ? obj.get("uuid").getAsString() : "";
        String name = obj.has("name") ? obj.get("name").getAsString() : "";
        float[] origin = obj.has("origin") ? getVec3(obj, "origin", 0.0F) : new float[]{0, 0, 0};
        float[] rot = obj.has("rotation") ? getVec3(obj, "rotation", 0.0F) : new float[]{0, 0, 0};
        Node node = new Node(uuid, name, origin, rot);
        if (obj.has("children") && obj.get("children").isJsonArray()) {
            for (JsonElement ce : obj.getAsJsonArray("children")) {
                if (ce.isJsonPrimitive()) {
                    node.cubeUuids.add(ce.getAsString());
                } else if (ce.isJsonObject()) {
                    node.children.add(parseNode(ce.getAsJsonObject()));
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

    private enum Dir { NORTH, SOUTH, WEST, EAST, UP, DOWN }

    private record Face(Dir dir, int texIdx, float u0, float v0, float u1, float v1, int rotation) {}

    private static final class Cube {
        final float[] from, to, origin, rotation;
        final boolean hasRotation, visible;
        final List<Face> faces;

        Cube(float[] from, float[] to, float[] origin, float[] rotation, boolean visible, List<Face> faces) {
            this.from = from;
            this.to = to;
            this.origin = origin;
            this.rotation = rotation;
            this.hasRotation = Math.abs(rotation[0]) > 0.01F || Math.abs(rotation[1]) > 0.01F || Math.abs(rotation[2]) > 0.01F;
            this.visible = visible;
            this.faces = faces;
        }
    }

    private static final class Node {
        final String uuid, name;
        final float[] origin, rotation;
        final List<String> cubeUuids = new ArrayList<>();
        final List<Node> children = new ArrayList<>();

        Node(String uuid, String name, float[] origin, float[] rotation) {
            this.uuid = uuid;
            this.name = name;
            this.origin = origin;
            this.rotation = rotation;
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
