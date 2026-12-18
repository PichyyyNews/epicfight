package yesman.epicfight.client.renderer.hair;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import yesman.epicfight.main.EpicFightMod;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class GltfHairModel {
    private static final Map<ResourceLocation, GltfHairModel> CACHE = new ConcurrentHashMap<>();

    private final ResourceLocation texture;
    private final List<GltfNode> rootNodes;
    private final float centerX;
    private final float centerY;
    private final float centerZ;
    private final float fitScale;

    private GltfHairModel(ResourceLocation texture, List<GltfNode> rootNodes, float centerX, float centerY, float centerZ, float fitScale) {
        this.texture = texture;
        this.rootNodes = rootNodes;
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
        this.fitScale = fitScale;
    }

    public static GltfHairModel getOrLoad(ResourceLocation location) {
        return CACHE.computeIfAbsent(location, GltfHairModel::load);
    }

    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (this.texture == null || this.rootNodes.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        poseStack.scale(this.fitScale, this.fitScale, this.fitScale);
        poseStack.translate(-this.centerX, -this.centerY, -this.centerZ);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(this.texture));
        for (GltfNode node : this.rootNodes) {
            renderNode(node, poseStack, consumer, packedLight);
        }
        poseStack.popPose();
    }

    private static void renderNode(GltfNode node, PoseStack poseStack, VertexConsumer consumer, int packedLight) {
        poseStack.pushPose();
        if (node.translation != null) {
            poseStack.translate(node.translation[0], node.translation[1], node.translation[2]);
        }
        if (node.rotation != null) {
            poseStack.mulPose(new Quaternionf(node.rotation[0], node.rotation[1], node.rotation[2], node.rotation[3]));
        }
        if (node.scale != null) {
            poseStack.scale(node.scale[0], node.scale[1], node.scale[2]);
        }

        if (node.primitives != null) {
            PoseStack.Pose pose = poseStack.last();
            Matrix4f mat = pose.pose();
            for (GltfPrimitive prim : node.primitives) {
                for (int i = 0; i < prim.indices.length; i += 3) {
                    int i0 = prim.indices[i];
                    int i1 = prim.indices[i + 1];
                    int i2 = prim.indices[i + 2];
                    emitVertex(consumer, pose, mat, prim, i0, packedLight);
                    emitVertex(consumer, pose, mat, prim, i1, packedLight);
                    emitVertex(consumer, pose, mat, prim, i2, packedLight);
                    emitVertex(consumer, pose, mat, prim, i2, packedLight);
                }
            }
        }

        for (GltfNode child : node.children) {
            renderNode(child, poseStack, consumer, packedLight);
        }
        poseStack.popPose();
    }

    private static void emitVertex(VertexConsumer consumer, PoseStack.Pose pose, Matrix4f mat, GltfPrimitive prim, int idx, int packedLight) {
        float x = prim.positions[idx * 3];
        float y = prim.positions[idx * 3 + 1];
        float z = prim.positions[idx * 3 + 2];
        float nx = prim.normals != null ? prim.normals[idx * 3] : 0.0F;
        float ny = prim.normals != null ? prim.normals[idx * 3 + 1] : 1.0F;
        float nz = prim.normals != null ? prim.normals[idx * 3 + 2] : 0.0F;
        float u = prim.uvs != null ? prim.uvs[idx * 2] : 0.0F;
        float v = prim.uvs != null ? prim.uvs[idx * 2 + 1] : 0.0F;

        consumer.addVertex(mat, x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
    }

    private static GltfHairModel load(ResourceLocation location) {
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(location);
            if (res.isEmpty()) {
                return new GltfHairModel(null, List.of(), 0.0F, 0.0F, 0.0F, 1.0F);
            }
            JsonObject root;
            try (InputStreamReader reader = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
                root = JsonParser.parseReader(reader).getAsJsonObject();
            }

            // 1. Decode embedded texture
            ResourceLocation texLoc = null;
            if (root.has("images")) {
                JsonArray images = root.getAsJsonArray("images");
                if (!images.isEmpty()) {
                    String uri = images.get(0).getAsJsonObject().get("uri").getAsString();
                    int comma = uri.indexOf(',');
                    if (comma >= 0) {
                        byte[] pngBytes = Base64.getDecoder().decode(uri.substring(comma + 1));
                        NativeImage img = NativeImage.read(new ByteArrayInputStream(pngBytes));
                        DynamicTexture dynTex = new DynamicTexture(img);
                        texLoc = EpicFightMod.identifier("dynamic_hair_" + location.getPath().replace('/', '_'));
                        Minecraft.getInstance().getTextureManager().register(texLoc, dynTex);
                    }
                }
            }

            // 2. Decode buffers
            List<byte[]> buffers = new ArrayList<>();
            if (root.has("buffers")) {
                for (JsonElement el : root.getAsJsonArray("buffers")) {
                    String uri = el.getAsJsonObject().get("uri").getAsString();
                    int comma = uri.indexOf(',');
                    buffers.add(Base64.getDecoder().decode(uri.substring(comma + 1)));
                }
            }

            JsonArray bufferViews = root.getAsJsonArray("bufferViews");
            JsonArray accessors = root.getAsJsonArray("accessors");
            JsonArray meshes = root.getAsJsonArray("meshes");
            JsonArray nodesJson = root.getAsJsonArray("nodes");

            // 3. Parse nodes
            List<GltfNode> allNodes = new ArrayList<>();
            for (int i = 0; i < nodesJson.size(); i++) {
                JsonObject nj = nodesJson.get(i).getAsJsonObject();
                GltfNode node = new GltfNode();
                node.name = nj.has("name") ? nj.get("name").getAsString() : "";
                if (nj.has("translation")) node.translation = toFloatArray(nj.getAsJsonArray("translation"));
                if (nj.has("rotation")) node.rotation = toFloatArray(nj.getAsJsonArray("rotation"));
                if (nj.has("scale")) node.scale = toFloatArray(nj.getAsJsonArray("scale"));
                if (nj.has("mesh")) {
                    int meshIdx = nj.get("mesh").getAsInt();
                    node.primitives = parseMesh(meshes.get(meshIdx).getAsJsonObject(), accessors, bufferViews, buffers);
                }
                allNodes.add(node);
            }

            for (int i = 0; i < nodesJson.size(); i++) {
                JsonObject nj = nodesJson.get(i).getAsJsonObject();
                if (nj.has("children")) {
                    for (JsonElement c : nj.getAsJsonArray("children")) {
                        allNodes.get(i).children.add(allNodes.get(c.getAsInt()));
                    }
                }
            }

            List<GltfNode> roots = new ArrayList<>();
            int sceneIdx = root.has("scene") ? root.get("scene").getAsInt() : 0;
            JsonArray sceneNodes = root.getAsJsonArray("scenes").get(sceneIdx).getAsJsonObject().getAsJsonArray("nodes");
            for (JsonElement el : sceneNodes) {
                roots.add(allNodes.get(el.getAsInt()));
            }

            // 4. Auto-measure HairBase (or fallback to all geometry) to align center onto MC head
            float[] baseBounds = new float[] { Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY };
            float[] allBounds = new float[] { Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY };
            for (GltfNode rootNode : roots) {
                accumulateBounds(rootNode, new Matrix4f(), baseBounds, allBounds);
            }
            float[] bounds = Float.isFinite(baseBounds[0]) ? baseBounds : allBounds;
            float cx = 0.0F;
            float cy = 0.0F;
            float cz = 0.0F;
            float fitScale = 0.28F;
            if (Float.isFinite(bounds[0])) {
                cx = (bounds[0] + bounds[3]) * 0.5F;
                cy = (bounds[1] + bounds[4]) * 0.5F;
                cz = (bounds[2] + bounds[5]) * 0.5F;
                float sizeY = bounds[4] - bounds[1];
                float sizeZ = bounds[5] - bounds[2];
                float refSize = Math.max(sizeY, sizeZ);
                if (refSize > 1.0E-4F) {
                    fitScale = 0.515F / refSize;
                }
            }

            return new GltfHairModel(texLoc, roots, cx, cy, cz, fitScale);
        } catch (Exception e) {
            EpicFightMod.LOGGER.error("Failed to load glTF hair model: {}", location, e);
            return new GltfHairModel(null, List.of(), 0.0F, 0.0F, 0.0F, 1.0F);
        }
    }

    private static void accumulateBounds(GltfNode node, Matrix4f parentMat, float[] baseBounds, float[] allBounds) {
        Matrix4f mat = new Matrix4f(parentMat);
        if (node.translation != null) {
            mat.translate(node.translation[0], node.translation[1], node.translation[2]);
        }
        if (node.rotation != null) {
            mat.rotate(new Quaternionf(node.rotation[0], node.rotation[1], node.rotation[2], node.rotation[3]));
        }
        if (node.scale != null) {
            mat.scale(node.scale[0], node.scale[1], node.scale[2]);
        }

        if (node.primitives != null) {
            boolean isHairBase = "HairBase".equalsIgnoreCase(node.name);
            org.joml.Vector3f tmp = new org.joml.Vector3f();
            for (GltfPrimitive prim : node.primitives) {
                for (int i = 0; i < prim.positions.length; i += 3) {
                    mat.transformPosition(prim.positions[i], prim.positions[i + 1], prim.positions[i + 2], tmp);
                    expandBounds(allBounds, tmp.x, tmp.y, tmp.z);
                    if (isHairBase) {
                        expandBounds(baseBounds, tmp.x, tmp.y, tmp.z);
                    }
                }
            }
        }

        for (GltfNode child : node.children) {
            accumulateBounds(child, mat, baseBounds, allBounds);
        }
    }

    private static void expandBounds(float[] b, float x, float y, float z) {
        if (x < b[0]) b[0] = x;
        if (y < b[1]) b[1] = y;
        if (z < b[2]) b[2] = z;
        if (x > b[3]) b[3] = x;
        if (y > b[4]) b[4] = y;
        if (z > b[5]) b[5] = z;
    }

    private static List<GltfPrimitive> parseMesh(JsonObject meshJson, JsonArray accessors, JsonArray bufferViews, List<byte[]> buffers) {
        List<GltfPrimitive> list = new ArrayList<>();
        for (JsonElement el : meshJson.getAsJsonArray("primitives")) {
            JsonObject pj = el.getAsJsonObject();
            JsonObject attrs = pj.getAsJsonObject("attributes");
            float[] pos = readFloatAccessor(attrs.get("POSITION").getAsInt(), 3, accessors, bufferViews, buffers);
            float[] norm = attrs.has("NORMAL") ? readFloatAccessor(attrs.get("NORMAL").getAsInt(), 3, accessors, bufferViews, buffers) : null;
            float[] uv = attrs.has("TEXCOORD_0") ? readFloatAccessor(attrs.get("TEXCOORD_0").getAsInt(), 2, accessors, bufferViews, buffers) : null;
            int[] idx = readIntAccessor(pj.get("indices").getAsInt(), accessors, bufferViews, buffers);
            list.add(new GltfPrimitive(pos, norm, uv, idx));
        }
        return list;
    }

    private static float[] readFloatAccessor(int accIdx, int components, JsonArray accessors, JsonArray bufferViews, List<byte[]> buffers) {
        JsonObject acc = accessors.get(accIdx).getAsJsonObject();
        int count = acc.get("count").getAsInt();
        int viewIdx = acc.get("bufferView").getAsInt();
        int accOffset = acc.has("byteOffset") ? acc.get("byteOffset").getAsInt() : 0;
        JsonObject view = bufferViews.get(viewIdx).getAsJsonObject();
        int bufIdx = view.get("buffer").getAsInt();
        int viewOffset = view.has("byteOffset") ? view.get("byteOffset").getAsInt() : 0;
        int stride = view.has("byteStride") ? view.get("byteStride").getAsInt() : components * 4;

        ByteBuffer bb = ByteBuffer.wrap(buffers.get(bufIdx)).order(ByteOrder.LITTLE_ENDIAN);
        float[] out = new float[count * components];
        for (int i = 0; i < count; i++) {
            int base = viewOffset + accOffset + i * stride;
            for (int c = 0; c < components; c++) {
                out[i * components + c] = bb.getFloat(base + c * 4);
            }
        }
        return out;
    }

    private static int[] readIntAccessor(int accIdx, JsonArray accessors, JsonArray bufferViews, List<byte[]> buffers) {
        JsonObject acc = accessors.get(accIdx).getAsJsonObject();
        int count = acc.get("count").getAsInt();
        int compType = acc.get("componentType").getAsInt();
        int viewIdx = acc.get("bufferView").getAsInt();
        int accOffset = acc.has("byteOffset") ? acc.get("byteOffset").getAsInt() : 0;
        JsonObject view = bufferViews.get(viewIdx).getAsJsonObject();
        int bufIdx = view.get("buffer").getAsInt();
        int viewOffset = view.has("byteOffset") ? view.get("byteOffset").getAsInt() : 0;

        ByteBuffer bb = ByteBuffer.wrap(buffers.get(bufIdx)).order(ByteOrder.LITTLE_ENDIAN);
        int[] out = new int[count];
        int elemSize = (compType == 5123) ? 2 : (compType == 5121 ? 1 : 4);
        int stride = view.has("byteStride") ? view.get("byteStride").getAsInt() : elemSize;
        for (int i = 0; i < count; i++) {
            int pos = viewOffset + accOffset + i * stride;
            if (compType == 5123) out[i] = bb.getShort(pos) & 0xFFFF;
            else if (compType == 5121) out[i] = bb.get(pos) & 0xFF;
            else out[i] = bb.getInt(pos);
        }
        return out;
    }

    private static float[] toFloatArray(JsonArray arr) {
        float[] out = new float[arr.size()];
        for (int i = 0; i < arr.size(); i++) out[i] = arr.get(i).getAsFloat();
        return out;
    }

    private static class GltfNode {
        String name = "";
        float[] translation;
        float[] rotation;
        float[] scale;
        List<GltfPrimitive> primitives;
        final List<GltfNode> children = new ArrayList<>();
    }

    private record GltfPrimitive(float[] positions, float[] normals, float[] uvs, int[] indices) {
    }
}
