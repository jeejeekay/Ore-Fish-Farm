package IGoByJake.orefishfarm.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A fish shape read straight from its model file ({@code models/fish/<fish>.json}, an ordinary block/item model of
 * boxes with a parent chain), as plain corners ready to draw with the fish's own texture file. Minecraft's model
 * baking changes with nearly every version; this doesn't use it.
 */
public final class FishMesh {
    /** The quads that share one texture: 4 corners each of x, y, z, u, v (blocks, 0-1), and per quad a normal and a glow (0-15).
     * glass: the see-through ones, marked with a tint by the build (splitFishModels) on fish where they cover something. */
    public record Part(ResourceLocation texture, boolean glass, float[] corners, float[] normals, int[] glow) {
        /** Adds every quad to {@code out}, which draws with this part's texture. */
        public void draw(PoseStack.Pose pose, VertexConsumer out, int light) {
            for (int q = 0; q < this.glow.length; q++) {
                int block = Math.max(light & 0xFFFF, this.glow[q] << 4), sky = Math.max(light >>> 16 & 0xFFFF, this.glow[q] << 4);
                for (int i = 0; i < 4; i++) {
                    int at = (q * 4 + i) * 5;
                    out.addVertex(pose, this.corners[at], this.corners[at + 1], this.corners[at + 2])
                            .setColor(255, 255, 255, 255)
                            .setUv(this.corners[at + 3], this.corners[at + 4])
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(block | sky << 16)
                            .setNormal(pose, this.normals[q * 3], this.normals[q * 3 + 1], this.normals[q * 3 + 2]);
                }
            }
        }
    }

    public final List<Part> parts;
    public final float minX, maxX, minY, maxY;

    private FishMesh(List<Part> parts) {
        this.parts = parts;
        float x0 = 1, x1 = 0, y0 = 1, y1 = 0;
        for (Part p : parts) {
            for (int i = 0; i < p.corners.length; i += 5) {
                x0 = Math.min(x0, p.corners[i]);
                x1 = Math.max(x1, p.corners[i]);
                y0 = Math.min(y0, p.corners[i + 1]);
                y1 = Math.max(y1, p.corners[i + 1]);
            }
        }
        this.minX = x0;
        this.maxX = x1;
        this.minY = y0;
        this.maxY = y1;
    }

    /** The model {@code <id>} (as in {@code orefishfarm:fish/dorado}), or null when there's no such file. */
    @Nullable
    public static FishMesh load(ResourceManager resources, ResourceLocation id) {
        JsonObject own = read(resources, id);
        if (own == null) return null;
        Map<String, String> textures = new HashMap<>();
        JsonArray elements = null;
        JsonObject at = own;
        for (int depth = 0; at != null && depth < 16; depth++) {
            if (at.has("textures")) {
                for (var t : at.getAsJsonObject("textures").entrySet())
                    if (t.getValue().isJsonPrimitive()) textures.putIfAbsent(t.getKey(), t.getValue().getAsString());
            }
            if (elements == null && at.has("elements")) elements = at.getAsJsonArray("elements");
            at = at.has("parent") ? read(resources, ResourceLocation.parse(at.get("parent").getAsString())) : null;
        }
        if (elements == null) return null;
        Map<ResourceLocation, Builder> byTexture = new LinkedHashMap<>(), glass = new LinkedHashMap<>();
        for (JsonElement e : elements) box(e.getAsJsonObject(), textures, byTexture, glass);
        List<Part> parts = new ArrayList<>();
        byTexture.forEach((texture, b) -> parts.add(b.done(texture, false)));
        glass.forEach((texture, b) -> parts.add(b.done(texture, true)));
        return new FishMesh(List.copyOf(parts));
    }

    @Nullable
    private static JsonObject read(ResourceManager resources, ResourceLocation id) {
        var file = resources.getResource(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "models/" + id.getPath() + ".json"));
        if (file.isEmpty()) return null;
        try (Reader r = file.get().openAsReader()) {
            return JsonParser.parseReader(r).getAsJsonObject();
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger("orefishfarm").warn("Couldn't read fish model {}: {}", id, e.toString());
            return null;
        }
    }

    private static final class Builder {
        final List<float[]> corners = new ArrayList<>(), normals = new ArrayList<>();
        final List<Integer> glow = new ArrayList<>();

        Part done(ResourceLocation texture, boolean glass) {
            float[] c = new float[this.corners.size() * 20], n = new float[this.corners.size() * 3];
            for (int i = 0; i < this.corners.size(); i++) {
                System.arraycopy(this.corners.get(i), 0, c, i * 20, 20);
                System.arraycopy(this.normals.get(i), 0, n, i * 3, 3);
            }
            return new Part(texture, glass, c, n, this.glow.stream().mapToInt(Integer::intValue).toArray());
        }
    }

    private static Vector3f vec(JsonArray a) {
        return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }

    private static void box(JsonObject e, Map<String, String> textures, Map<ResourceLocation, Builder> out, Map<ResourceLocation, Builder> glass) {
        Vector3f f = vec(e.getAsJsonArray("from")), t = vec(e.getAsJsonArray("to"));
        int glow = e.has("light_emission") ? e.get("light_emission").getAsInt() : 0;
        // "shade": false marks a fish's lights (the Pearl-eye's, the Red Lampfish's, the Anglowfish's lure): full bright
        if (e.has("shade") && !e.get("shade").getAsBoolean()) glow = 15;
        for (String key : new String[]{"forge_data", "neoforge_data"})
            if (e.has(key) && e.getAsJsonObject(key).has("block_light")) glow = Math.max(glow, e.getAsJsonObject(key).get("block_light").getAsInt());
        Matrix4f turn = turn(e);
        for (var side : e.getAsJsonObject("faces").entrySet()) {
            Direction d = Direction.byName(side.getKey());
            JsonObject face = side.getValue().getAsJsonObject();
            ResourceLocation texture = texture(face.get("texture").getAsString(), textures);
            if (d == null || texture == null) continue;
            float[] uv = uv(d, face, f, t);
            int spin = face.has("rotation") ? face.get("rotation").getAsInt() / 90 : 0;
            float[] c = new float[20];
            for (int i = 0; i < 4; i++) {
                Vector3f p = corner(d, i, f, t).div(16F);
                if (turn != null) turn.transformPosition(p);
                int s = (i + spin) % 4;
                c[i * 5] = p.x;
                c[i * 5 + 1] = p.y;
                c[i * 5 + 2] = p.z;
                c[i * 5 + 3] = (s == 0 || s == 1 ? uv[0] : uv[2]) / 16F;
                c[i * 5 + 4] = (s == 0 || s == 3 ? uv[1] : uv[3]) / 16F;
            }
            // lit as the way it mostly faces, like Minecraft's own item models
            Vector3f n = d.step();
            if (turn != null) turn.transformDirection(n);
            Direction lit = Direction.getApproximateNearest(n.x, n.y, n.z);
            Builder b = (face.has("tintindex") ? glass : out).computeIfAbsent(texture, k -> new Builder());
            b.corners.add(c);
            b.normals.add(new float[]{lit.getStepX(), lit.getStepY(), lit.getStepZ()});
            b.glow.add(glow);
        }
    }

    /** The box's tilt about its origin (stretched when it says "rescale"), or null for none. */
    @Nullable
    private static Matrix4f turn(JsonObject e) {
        if (!e.has("rotation")) return null;
        JsonObject r = e.getAsJsonObject("rotation");
        float angle = r.has("angle") ? r.get("angle").getAsFloat() : 0;
        if (angle == 0) return null;
        Vector3f o = vec(r.getAsJsonArray("origin")).div(16F);
        String axis = r.get("axis").getAsString();
        float x = axis.equals("x") ? 1 : 0, y = axis.equals("y") ? 1 : 0, z = axis.equals("z") ? 1 : 0;
        Matrix4f m = new Matrix4f().translation(o);
        if (r.has("rescale") && r.get("rescale").getAsBoolean()) {
            float k = 1F / (float) Math.cos(Math.toRadians(Math.abs(angle) > 22.5F ? 45 : 22.5));
            m.scale(x == 1 ? 1 : k, y == 1 ? 1 : k, z == 1 ? 1 : k);
        }
        return m.rotate((float) Math.toRadians(angle), x, y, z).translate(-o.x, -o.y, -o.z);
    }

    @Nullable
    private static ResourceLocation texture(String ref, Map<String, String> textures) {
        for (int i = 0; i < 16 && ref != null && ref.startsWith("#"); i++) ref = textures.get(ref.substring(1));
        if (ref == null || ref.startsWith("#")) return null;
        ResourceLocation id = ResourceLocation.parse(ref);
        return ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "textures/" + id.getPath() + ".png");
    }

    private static float[] uv(Direction d, JsonObject face, Vector3f f, Vector3f t) {
        if (face.has("uv")) {
            JsonArray a = face.getAsJsonArray("uv");
            return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat(), a.get(3).getAsFloat()};
        }
        return switch (d) {
            case DOWN -> new float[]{f.x, 16 - t.z, t.x, 16 - f.z};
            case UP -> new float[]{f.x, f.z, t.x, t.z};
            case NORTH -> new float[]{16 - t.x, 16 - t.y, 16 - f.x, 16 - f.y};
            case SOUTH -> new float[]{f.x, 16 - t.y, t.x, 16 - f.y};
            case WEST -> new float[]{f.z, 16 - t.y, t.z, 16 - f.y};
            case EAST -> new float[]{16 - t.z, 16 - t.y, 16 - f.z, 16 - f.y};
        };
    }

    /** Corner {@code i} of a box's face, in Minecraft's own order (top left of the texture first, then down). */
    private static Vector3f corner(Direction d, int i, Vector3f f, Vector3f t) {
        boolean low = i == 1 || i == 2, right = i >= 2;
        return switch (d) {
            case DOWN -> new Vector3f(right ? t.x : f.x, f.y, low ? f.z : t.z);
            case UP -> new Vector3f(right ? t.x : f.x, t.y, low ? t.z : f.z);
            case NORTH -> new Vector3f(right ? f.x : t.x, low ? f.y : t.y, f.z);
            case SOUTH -> new Vector3f(right ? t.x : f.x, low ? f.y : t.y, t.z);
            case WEST -> new Vector3f(f.x, low ? f.y : t.y, right ? t.z : f.z);
            case EAST -> new Vector3f(t.x, low ? f.y : t.y, right ? f.z : t.z);
        };
    }
}
