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
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.world.character.HairColor;
import yesman.epicfight.world.character.SkinTone;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class GltfHairModel {
    private static final int GLB_MAGIC = 0x46546C67;       // "glTF"
    private static final int GLB_CHUNK_JSON = 0x4E4F534A;  // "JSON"
    private static final int GLB_CHUNK_BIN = 0x004E4942;   // "BIN\0"

    private static final Map<ResourceLocation, GltfHairModel> CACHE = new ConcurrentHashMap<>();

    private final ResourceLocation modelLocation;
    private final byte[] rawPngBytes;
    private final Map<HairColor, ResourceLocation> tintedTextures = new EnumMap<>(HairColor.class);
    private final Map<SkinTone, ResourceLocation> skinTintedTextures = new EnumMap<>(SkinTone.class);
    private final List<GltfNode> rootNodes;
    private final float centerX;
    private final float centerY;
    private final float centerZ;
    private final float fitScale;

    private GltfHairModel(ResourceLocation modelLocation, byte[] rawPngBytes, List<GltfNode> rootNodes,
                          float centerX, float centerY, float centerZ, float fitScale) {
        this.modelLocation = modelLocation;
        this.rawPngBytes = rawPngBytes;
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
        this.render(poseStack, bufferSource, packedLight, HairColor.NATURAL);
    }

    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, HairColor color) {
        if (this.rawPngBytes == null || this.rootNodes.isEmpty()) {
            return;
        }
        HairColor safeColor = color != null ? color : HairColor.NATURAL;
        ResourceLocation tex = this.getOrCreateTexture(safeColor);
        if (tex == null) {
            return;
        }
        poseStack.pushPose();
        poseStack.scale(this.fitScale, this.fitScale, this.fitScale);
        poseStack.translate(-this.centerX, -this.centerY, -this.centerZ);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(tex));
        for (GltfNode node : this.rootNodes) {
            renderNode(node, poseStack, consumer, packedLight);
        }
        poseStack.popPose();
    }

    /**
     * Renders a racial ear/accessory model recolored to match the character's SkinTone.
     */
    public void renderWithSkinTone(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, SkinTone skinTone) {
        if (this.rawPngBytes == null || this.rootNodes.isEmpty()) {
            return;
        }
        SkinTone safeTone = skinTone != null ? skinTone : SkinTone.NORMAL;
        ResourceLocation tex = this.getOrCreateSkinTexture(safeTone);
        if (tex == null) {
            return;
        }
        poseStack.pushPose();
        poseStack.scale(this.fitScale, this.fitScale, this.fitScale);
        poseStack.translate(-this.centerX, -this.centerY, -this.centerZ);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(tex));
        for (GltfNode node : this.rootNodes) {
            renderNode(node, poseStack, consumer, packedLight);
        }
        poseStack.popPose();
    }

    private ResourceLocation getOrCreateSkinTexture(SkinTone tone) {
        return this.skinTintedTextures.computeIfAbsent(tone, t -> {
            try {
                NativeImage img = NativeImage.read(new ByteArrayInputStream(this.rawPngBytes));
                int tr = t.getTargetR();
                int tg = t.getTargetG();
                int tb = t.getTargetB();
                for (int y = 0; y < img.getHeight(); y++) {
                    for (int x = 0; x < img.getWidth(); x++) {
                        int abgr = img.getPixelRGBA(x, y);
                        int a = FastColor.ABGR32.alpha(abgr);
                        if (a == 0) continue;
                        int r = FastColor.ABGR32.red(abgr);
                        int g = FastColor.ABGR32.green(abgr);
                        int b = FastColor.ABGR32.blue(abgr);
                        float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
                        float shade = Mth.clamp(lum / 0.62F, 0.28F, 1.15F);
                        int nr = Mth.clamp(Math.round(tr * shade), 0, 255);
                        int ng = Mth.clamp(Math.round(tg * shade), 0, 255);
                        int nb = Mth.clamp(Math.round(tb * shade), 0, 255);
                        img.setPixelRGBA(x, y, FastColor.ABGR32.color(a, nb, ng, nr));
                    }
                }
                DynamicTexture dynTex = new DynamicTexture(img);
                String safePath = this.modelLocation.getPath().replaceAll("[^a-z0-9_]", "_");
                ResourceLocation id = EpicFightMod.identifier("dynamic_skin_part_" + safePath + "_" + t.getId());
                Minecraft.getInstance().getTextureManager().register(id, dynTex);
                return id;
            } catch (Exception e) {
                EpicFightMod.LOGGER.error("Failed to build skin-tinted part texture {} ({})", this.modelLocation, t.getId(), e);
                return null;
            }
        });
    }

    private ResourceLocation getOrCreateTexture(HairColor color) {
        return this.tintedTextures.computeIfAbsent(color, c -> {
            try {
                NativeImage img = NativeImage.read(new ByteArrayInputStream(this.rawPngBytes));
                if (c != HairColor.NATURAL) {
                    int tr = c.getR();
                    int tg = c.getG();
                    int tb = c.getB();
                    for (int y = 0; y < img.getHeight(); y++) {
                        for (int x = 0; x < img.getWidth(); x++) {
                            int abgr = img.getPixelRGBA(x, y);
                            int a = FastColor.ABGR32.alpha(abgr);
                            if (a == 0) continue;
                            int r = FastColor.ABGR32.red(abgr);
                            int g = FastColor.ABGR32.green(abgr);
                            int b = FastColor.ABGR32.blue(abgr);
                            int max = Math.max(r, Math.max(g, b));
                            int min = Math.min(r, Math.min(g, b));
                            // Keep already-colored ribbons/accessories (e.g. Samurai headband) intact
                            if (max - min > 14) continue;

                            float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
                            // Lift dark grayscale hair textures so bright colors (blonde, pink, cyan) look vibrant
                            float shade = Mth.clamp(lum / 0.48F, 0.15F, 1.15F);
                            int nr = Mth.clamp(Math.round(tr * shade), 0, 255);
                            int ng = Mth.clamp(Math.round(tg * shade), 0, 255);
                            int nb = Mth.clamp(Math.round(tb * shade), 0, 255);
                            img.setPixelRGBA(x, y, FastColor.ABGR32.color(a, nb, ng, nr));
                        }
                    }
                }
                DynamicTexture dynTex = new DynamicTexture(img);
                String safePath = this.modelLocation.getPath().replaceAll("[^a-z0-9_]", "_");
                ResourceLocation id = EpicFightMod.identifier("dynamic_hair_" + safePath + "_" + c.getId());
                Minecraft.getInstance().getTextureManager().register(id, dynTex);
                return id;
            } catch (Exception e) {
                EpicFightMod.LOGGER.error("Failed to build hair texture {} ({})", this.modelLocation, c.getId(), e);
                return null;
            }
        });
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

    /**
     * Renders a racial ear/accessory model recolored to match the character's SkinTone.
     */
    public void renderWithSkinTone(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, SkinTone skinTone) {
        if (this.rawPngBytes == null || this.rootNodes.isEmpty()) {
            return;
        }
        SkinTone safeTone = skinTone != null ? skinTone : SkinTone.NORMAL;
        ResourceLocation tex = this.getOrCreateSkinTexture(safeTone);
        if (tex == null) {
            return;
        }
        poseStack.pushPose();
        poseStack.scale(this.fitScale, this.fitScale, this.fitScale);
        poseStack.translate(-this.centerX, -this.centerY, -this.centerZ);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(tex));
        for (GltfNode node : this.rootNodes) {
            renderNode(node, poseStack, consumer, packedLight);
        }
        poseStack.popPose();
    }

    private ResourceLocation getOrCreateSkinTexture(SkinTone tone) {
        return this.skinTintedTextures.computeIfAbsent(tone, t -> {
            try {
                NativeImage img = NativeImage.read(new ByteArrayInputStream(this.rawPngBytes));
                int tr = t.getTargetR();
                int tg = t.getTargetG();
                int tb = t.getTargetB();
                for (int y = 0; y < img.getHeight(); y++) {
                    for (int x = 0; x < img.getWidth(); x++) {
                        int abgr = img.getPixelRGBA(x, y);
                        int a = FastColor.ABGR32.alpha(abgr);
                        if (a == 0) continue;
                        int r = FastColor.ABGR32.red(abgr);
                        int g = FastColor.ABGR32.green(abgr);
                        int b = FastColor.ABGR32.blue(abgr);
                        float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
                        float shade = Mth.clamp(lum / 0.62F, 0.28F, 1.15F);
                        int nr = Mth.clamp(Math.round(tr * shade), 0, 255);
                        int ng = Mth.clamp(Math.round(tg * shade), 0, 255);
                        int nb = Mth.clamp(Math.round(tb * shade), 0, 255);
                        img.setPixelRGBA(x, y, FastColor.ABGR32.color(a, nb, ng, nr));
                    }
                }
                DynamicTexture dynTex = new DynamicTexture(img);
                String safePath = this.modelLocation.getPath().replaceAll("[^a-z0-9_]", "_");
                ResourceLocation id = EpicFightMod.identifier("dynamic_skin_part_" + safePath + "_" + t.getId());
                Minecraft.getInstance().getTextureManager().register(id, dynTex);
                return id;
            } catch (Exception e) {
                EpicFightMod.LOGGER.error("Failed to build skin-tinted part texture {} ({})", this.modelLocation, t.getId(), e);
                return null;
            }
        });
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
                return new GltfHairModel(location, null, List.of(), 0.0F, 0.0F, 0.0F, 1.0F);
            }
            byte[] fileBytes;
            try (InputStream is = res.get().open()) {
                fileBytes = is.readAllBytes();
            }

            JsonObject root;
            List<byte[]> buffers = new ArrayList<>();

            if (fileBytes.length >= 12 && ByteBuffer.wrap(fileBytes).order(ByteOrder.LITTLE_ENDIAN).getInt(0) == GLB_MAGIC) {
                // Binary glTF (.glb)
                ByteBuffer bb = ByteBuffer.wrap(fileBytes).order(ByteOrder.LITTLE_ENDIAN);
                int totalLen = bb.getInt(8);
                int pos = 12;
                String jsonStr = null;
                byte[] binChunk = null;
                while (pos + 8 <= Math.min(totalLen, fileBytes.length)) {
                    int chunkLen = bb.getInt(pos);
                    int chunkType = bb.getInt(pos + 4);
                    pos += 8;
                    int end = Math.min(pos + chunkLen, fileBytes.length);
                    if (chunkType == GLB_CHUNK_JSON) {
                        jsonStr = new String(fileBytes, pos, end - pos, StandardCharsets.UTF_8);
                    } else if (chunkType == GLB_CHUNK_BIN) {
                        binChunk = new byte[end - pos];
                        System.arraycopy(fileBytes, pos, binChunk, 0, end - pos);
                    }
                    pos += chunkLen;
                }
                if (jsonStr == null) {
                    return new GltfHairModel(location, null, List.of(), 0.0F, 0.0F, 0.0F, 1.0F);
                }
                root = JsonParser.parseString(jsonStr).getAsJsonObject();
                if (binChunk != null) {
                    buffers.add(binChunk);
                }
            } else {
                // JSON glTF (.gltf)
                root = JsonParser.parseString(new String(fileBytes, StandardCharsets.UTF_8)).getAsJsonObject();
                if (root.has("buffers")) {
                    for (JsonElement el : root.getAsJsonArray("buffers")) {
                        String uri = el.getAsJsonObject().get("uri").getAsString();
                        int comma = uri.indexOf(',');
                        buffers.add(Base64.getDecoder().decode(uri.substring(comma + 1)));
                    }
                }
            }

            JsonArray bufferViews = root.getAsJsonArray("bufferViews");
            JsonArray accessors = root.getAsJsonArray("accessors");
            JsonArray meshes = root.getAsJsonArray("meshes");
            JsonArray nodesJson = root.getAsJsonArray("nodes");

            // Extract raw PNG bytes from either bufferView (.glb) or data URI (.gltf)
            byte[] pngBytes = null;
            if (root.has("images")) {
                JsonArray images = root.getAsJsonArray("images");
                if (!images.isEmpty()) {
                    JsonObject im = images.get(0).getAsJsonObject();
                    if (im.has("bufferView")) {
                        JsonObject view = bufferViews.get(im.get("bufferView").getAsInt()).getAsJsonObject();
                        int bufIdx = view.has("buffer") ? view.get("buffer").getAsInt() : 0;
                        int off = view.has("byteOffset") ? view.get("byteOffset").getAsInt() : 0;
                        int len = view.get("byteLength").getAsInt();
                        pngBytes = new byte[len];
                        System.arraycopy(buffers.get(bufIdx), off, pngBytes, 0, len);
                    } else if (im.has("uri")) {
                        String uri = im.get("uri").getAsString();
                        int comma = uri.indexOf(',');
                        if (comma >= 0) {
                            pngBytes = Base64.getDecoder().decode(uri.substring(comma + 1));
                        }
                    }
                }
            }

            // Fallback: if .glb has no embedded PNG (e.g. Horns_Small.glb), load sibling .png
            if (pngBytes == null) {
                String path = location.getPath();
                int dot = path.lastIndexOf('.');
                if (dot > 0) {
                    ResourceLocation pngLoc = ResourceLocation.fromNamespaceAndPath(location.getNamespace(), path.substring(0, dot) + ".png");
                    Optional<Resource> pngRes = Minecraft.getInstance().getResourceManager().getResource(pngLoc);
                    if (pngRes.isPresent()) {
                        try (InputStream pis = pngRes.get().open()) {
                            pngBytes = pis.readAllBytes();
                        }
                    }
                }
            }

            // Parse nodes hierarchy
            List<GltfNode> allNodes = new ArrayList<>();
            float[] headTrans = null;
            for (int i = 0; i < nodesJson.size(); i++) {
                JsonObject nj = nodesJson.get(i).getAsJsonObject();
                GltfNode node = new GltfNode();
                node.name = nj.has("name") ? nj.get("name").getAsString() : "";
                if (nj.has("translation")) node.translation = toFloatArray(nj.getAsJsonArray("translation"));
                if (nj.has("rotation")) node.rotation = toFloatArray(nj.getAsJsonArray("rotation"));
                if (nj.has("scale")) node.scale = toFloatArray(nj.getAsJsonArray("scale"));
                if ("Head".equalsIgnoreCase(node.name) && node.translation != null && headTrans == null) {
                    headTrans = node.translation;
                }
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

            // Use canonical Hytale head pivot & uniform scale (0.295F ≈ Minecraft hat layer)
            String pathStr = location.getPath();
            boolean isFacialHair = pathStr.contains("facial_hair/");
            boolean isEars = pathStr.contains("ears/");
            boolean isHorns = pathStr.contains("horns/");
            float cx;
            float cy;
            float cz;
            float fitScale = 0.295F;
            if (isEars) {
                // Hytale ear attachments sit at [±0.9375, 3.875, 0] in world space (same frame as head hair)
                cx = 0.0F;
                cy = 3.9375F;
                cz = 0.1875F;
            } else if (isHorns) {
                // Horns_Small has Head origin at [0,0,0] with horn sockets at [±0.656, 0.194, 0.619]
                cx = 0.0F;
                cy = -0.30F;
                cz = 0.0F;
            } else if (isFacialHair) {
                if (headTrans != null && headTrans.length >= 3 && headTrans[1] > 1.0F) {
                    cx = headTrans[0];
                    cy = headTrans[1] + 1.25F;
                    cz = headTrans[2] + 0.0625F;
                } else {
                    // Beard_Anchor has Head at [0,0,0] already centered on the head
                    cx = 0.0F;
                    cy = 0.0F;
                    cz = 0.0F;
                }
            } else if (headTrans != null && headTrans.length >= 3) {
                cx = headTrans[0];
                cy = headTrans[1] + 0.9375F;
                cz = headTrans[2] + 0.1875F;
            } else {
                // BobCut has Head translation [0,0,0]
                cx = 0.0F;
                cy = 0.9375F;
                cz = 0.1875F;
            }

            return new GltfHairModel(location, pngBytes, roots, cx, cy, cz, fitScale);
        } catch (Exception e) {
            EpicFightMod.LOGGER.error("Failed to load hair model: {}", location, e);
            return new GltfHairModel(location, null, List.of(), 0.0F, 0.0F, 0.0F, 1.0F);
        }
    }

    private static void accumulateBaseBounds(GltfNode node, Matrix4f parentMat, float[] baseBounds) {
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
            String normalized = node.name.toLowerCase().replace("-", "").replace("_", "");
            if ("hairbase".equals(normalized)) {
                Vector3f tmp = new Vector3f();
                for (GltfPrimitive prim : node.primitives) {
                    for (int i = 0; i < prim.positions.length; i += 3) {
                        mat.transformPosition(prim.positions[i], prim.positions[i + 1], prim.positions[i + 2], tmp);
                        if (tmp.x < baseBounds[0]) baseBounds[0] = tmp.x;
                        if (tmp.y < baseBounds[1]) baseBounds[1] = tmp.y;
                        if (tmp.z < baseBounds[2]) baseBounds[2] = tmp.z;
                        if (tmp.x > baseBounds[3]) baseBounds[3] = tmp.x;
                        if (tmp.y > baseBounds[4]) baseBounds[4] = tmp.y;
                        if (tmp.z > baseBounds[5]) baseBounds[5] = tmp.z;
                    }
                }
            }
        }

        for (GltfNode child : node.children) {
            accumulateBaseBounds(child, mat, baseBounds);
        }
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
        int bufIdx = view.has("buffer") ? view.get("buffer").getAsInt() : 0;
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
        int bufIdx = view.has("buffer") ? view.get("buffer").getAsInt() : 0;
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
