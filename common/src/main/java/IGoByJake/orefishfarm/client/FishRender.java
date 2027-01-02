package IGoByJake.orefishfarm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Draws a fish side-on, for tanks, tank screens and the living fish mobs.
 *
 * <p>For an item {@code ns:path} it looks for a side-view model at {@code assets/ns/models/fish/path.json} (head
 * toward +x, in a 16x16x16 box), plus an optional {@code path_tail.json} that wags. Any resource pack can add one
 * for any mod's fish. With no model it falls back to the item's own sprite.
 *
 * <p>Articulated fish (salmon-style swimming) also have {@code path_front.json}: the front stays still and the body
 * model swings, carrying the tail with it.
 * <p>Joints: where the body swings and the tail wags come from the pivots of the "body" and "tail" groups in the
 * shape's Blockbench file (src/main/fishmodels, split at build time into assets/orefishfarm/fish_joints.json, keyed
 * by the model the fish file points at). A model with no entry there falls back to its pieces' edges: the front's
 * back edge for the body, the tail's front edge for the tail.
 */
public final class FishRender {
    private FishRender() {}

    private record Fish(FishMesh body, FishMesh tail, float jointX, @org.jetbrains.annotations.Nullable FishMesh front, float bodyJoint, float minY, float maxY) {}

    private static final Map<ResourceLocation, Fish> CACHE = new HashMap<>();
    private static final Fish NONE = new Fish(null, null, 0, null, 0, 0.375F, 0.625F);

    /** The bucket pictures the game has to bake (the fish shapes themselves are read by {@link FishMesh}). */
    public static void registerModels(ResourceManager rm, Consumer<ResourceLocation> add) {
        CACHE.clear();
        rm.listResources("models/item/fish_bucket", p -> p.getPath().endsWith(".json")).keySet().forEach(file -> {
            String path = file.getPath().substring("models/".length(), file.getPath().length() - ".json".length());
            add.accept(ResourceLocation.fromNamespaceAndPath(file.getNamespace(), path));
        });
        rm.listResources("models/item/fish_bucket_fish", p -> p.getPath().endsWith(".json")).keySet().forEach(file -> {
            String path = file.getPath().substring("models/".length(), file.getPath().length() - ".json".length());
            add.accept(ResourceLocation.fromNamespaceAndPath(file.getNamespace(), path));
        });
    }

    public static void clearCache() {
        CACHE.clear();
        joints = null;
    }

    /** Model id ("orefishfarm:fish_category/sturgzinc") -> {body joint x, tail joint x} in blocks; NaN = not set. */
    private static Map<String, float[]> joints;

    private static Map<String, float[]> joints() {
        if (joints != null) return joints;
        Map<String, float[]> out = new HashMap<>();
        var rm = Minecraft.getInstance().getResourceManager();
        rm.getResource(ResourceLocation.fromNamespaceAndPath("orefishfarm", "fish_joints.json")).ifPresent(res -> {
            try (var reader = res.openAsReader()) {
                var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
                for (var e : json.entrySet()) {
                    var o = e.getValue().getAsJsonObject();
                    float body = o.has("body") ? o.getAsJsonArray("body").get(0).getAsFloat() / 16 : Float.NaN;
                    float tail = o.has("tail") ? o.getAsJsonArray("tail").get(0).getAsFloat() / 16 : Float.NaN;
                    out.put(e.getKey(), new float[]{body, tail});
                }
            } catch (Exception ex) {
                org.slf4j.LoggerFactory.getLogger("orefishfarm").warn("Couldn't read fish_joints.json", ex);
            }
        });
        return joints = out;
    }

    /** The joints for fish model {@code fish/<path>}: its own entry, or the shape its file points at (parent). */
    private static float @org.jetbrains.annotations.Nullable [] jointsFor(ResourceLocation fishModel) {
        Map<String, float[]> all = joints();
        String own = fishModel.getNamespace() + ":fish/" + fishModel.getPath();
        if (all.containsKey(own)) return all.get(own);
        var rm = Minecraft.getInstance().getResourceManager();
        var file = ResourceLocation.fromNamespaceAndPath(fishModel.getNamespace(), "models/fish/" + fishModel.getPath() + ".json");
        try (var reader = rm.getResource(file).map(r -> { try { return r.openAsReader(); } catch (Exception e) { return null; } }).orElse(null)) {
            if (reader == null) return null;
            var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
            if (!json.has("parent")) return null;
            String parent = json.get("parent").getAsString();
            if (!parent.contains(":")) parent = "minecraft:" + parent;
            return all.get(parent);
        } catch (Exception e) {
            return null;
        }
    }

    private static Fish lookup(ItemStack stack) {
        return lookup(stack, "");
    }

    /** The model {@code fish/<item path><suffix>} (and its {@code _tail}); NONE if there isn't one. */
    private static Fish lookup(ItemStack stack, String suffix) {
        ResourceLocation item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (item == null) return NONE;
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(item.getNamespace(), item.getPath() + suffix);
        return CACHE.computeIfAbsent(id, k -> {
            var rm = Minecraft.getInstance().getResourceManager();
            FishMesh body = FishMesh.load(rm, ResourceLocation.fromNamespaceAndPath(k.getNamespace(), "fish/" + k.getPath()));
            if (body == null) return NONE;
            FishMesh tail = FishMesh.load(rm, ResourceLocation.fromNamespaceAndPath(k.getNamespace(), "fish/" + k.getPath() + "_tail"));
            if (tail == null && !suffix.isEmpty()) // a variant without its own tail uses the plain one
                tail = FishMesh.load(rm, ResourceLocation.fromNamespaceAndPath(item.getNamespace(), "fish/" + item.getPath() + "_tail"));
            FishMesh front = FishMesh.load(rm, ResourceLocation.fromNamespaceAndPath(k.getNamespace(), "fish/" + k.getPath() + "_front"));
            if (front == null && !suffix.isEmpty())
                front = FishMesh.load(rm, ResourceLocation.fromNamespaceAndPath(item.getNamespace(), "fish/" + item.getPath() + "_front"));
            float[] y = {1, 0};
            for (FishMesh part : new FishMesh[]{body, tail, front}) if (part != null) {
                y[0] = Math.min(y[0], part.minY);
                y[1] = Math.max(y[1], part.maxY);
            }
            float[] j = jointsFor(k);
            float tailJoint = tail == null ? 0.5F : j != null && !Float.isNaN(j[1]) ? j[1] : tail.maxX;
            float bodyJoint = front == null ? 0.5F : j != null && !Float.isNaN(j[0]) ? j[0] : front.minX;
            return new Fish(body, tail, tailJoint, front, bodyJoint, y[0], y[1]);
        });
    }

    /**
     * How high to lift a fish drawn {@code scale} long so it sits in a hitbox {@code boxHeight} tall: its model
     * centred in the box, and never with any part below the box's bottom (so big or deep-bodied fish don't sink
     * into the ground).
     */
    public static float lift(ItemStack stack, String variant, float scale, float boxHeight) {
        Fish fish = variant.isEmpty() ? NONE : lookup(stack, variant);
        if (fish.body == null) fish = lookup(stack);
        float centred = boxHeight / 2 - ((fish.minY + fish.maxY) / 2 - 0.5F) * scale;
        return Math.max(centred, (0.5F - fish.minY) * scale + 0.01F);
    }

    /** How high to lift a crawler drawn {@code scale} long so its foot is on the ground. */
    public static float stand(ItemStack stack, float scale) {
        return (0.5F - lookup(stack).minY) * scale;
    }

    /** How long this fish's model is, nose to tail (1 = a full block). */
    public static float length(ItemStack stack) {
        Fish fish = lookup(stack);
        if (fish.body == null) return 1;
        float lo = fish.body.minX, hi = fish.body.maxX;
        for (FishMesh part : new FishMesh[]{fish.tail, fish.front}) if (part != null) {
            lo = Math.min(lo, part.minX);
            hi = Math.max(hi, part.maxX);
        }
        return Math.max(0.1F, hi - lo);
    }

    /** How much of the wag the swinging body takes, and how much the tail adds on top, for articulated fish. */
    private static final float BODY_SWING = 0.35F, TAIL_SWING = 0.75F;

    public static boolean hasModel(ItemStack stack) {
        return !stack.isEmpty() && lookup(stack).body != null;
    }

    /**
     * Draws the fish centred on the current origin, head toward +x, 1 unit long at scale 1.
     * tailDeg: tail wag angle. Falls back to the item sprite (facing +z) when the fish has no model.
     */
    public static void render(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, float tailDeg) {
        render(stack, "", pose, buffers, light, tailDeg);
    }

    /** As {@link #render(ItemStack, PoseStack, MultiBufferSource, int, float)}, with a model variant (e.g. "_sheared") if it exists. */
    public static void render(ItemStack stack, String variant, PoseStack pose, MultiBufferSource buffers, int light, float tailDeg) {
        render(stack, variant, pose, buffers, light, tailDeg, true);
    }

    /**
     * As above. cull = false draws both sides of every face: for screens (the tank screen, Patchouli's entity pages)
     * that turn the model round with a rotation where vanilla uses a flip, which shows it mirrored. Mirrored, only
     * the faces' back sides point at the viewer, so with culling the near side of each box vanished and the inside of
     * the far side showed through it, texture reversed. Vanilla mobs never cull, so they hide this.
     */
    public static void render(ItemStack stack, String variant, PoseStack pose, MultiBufferSource buffers, int light, float tailDeg, boolean cull) {
        if (stack.isEmpty()) return;
        Fish fish = variant.isEmpty() ? NONE : lookup(stack, variant);
        if (fish.body == null) fish = lookup(stack);
        if (fish.body == null) {
            pose.pushPose();
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, null, 0);
            pose.popPose();
            return;
        }
        if (!hasGlass(fish)) {
            pieces(fish, pose, buffers, light, tailDeg, cull, null);
            return;
        }
        // What is inside the glass first (the Pearl-eye's eyes in its dome): the glass hides whatever is drawn after it.
        pieces(fish, pose, buffers, light, tailDeg, cull, false);
        pieces(fish, pose, buffers, light, tailDeg, cull, true);
    }

    private static boolean hasGlass(Fish fish) {
        for (FishMesh mesh : new FishMesh[]{fish.body, fish.tail, fish.front}) if (mesh != null)
            for (FishMesh.Part part : mesh.parts) if (part.glass()) return true;
        return false;
    }

    /**
     * The whole fish, its pieces posed. {@code glass}: only its see-through faces (true), only its solid ones (false)
     * or all of them (null).
     */
    private static void pieces(Fish fish, PoseStack pose, MultiBufferSource buffers, int light, float tailDeg, boolean cull, @org.jetbrains.annotations.Nullable Boolean glass) {
        pose.pushPose();
        pose.translate(-0.5F, -0.5F, -0.5F);
        float tailOwn = tailDeg;
        if (fish.front != null) {
            // Salmon-style: the front holds still, the body swings from the front's back edge, the tail follows.
            draw(fish.front, pose, buffers, light, cull, glass);
            pose.pushPose();
            pose.translate(fish.bodyJoint, 0.5F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(tailDeg * BODY_SWING));
            pose.translate(-fish.bodyJoint, -0.5F, -0.5F);
            tailOwn = tailDeg * TAIL_SWING;
        }
        draw(fish.body, pose, buffers, light, cull, glass);
        if (fish.tail != null) {
            pose.pushPose();
            pose.translate(fish.jointX, 0.5F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(tailOwn));
            pose.translate(-fish.jointX, -0.5F, -0.5F);
            draw(fish.tail, pose, buffers, light, cull, glass);
            pose.popPose();
        }
        if (fish.front != null) pose.popPose();
        pose.popPose();
    }

    /** One piece, drawn with its own texture file. */
    private static void draw(FishMesh mesh, PoseStack pose, MultiBufferSource buffers, int light, boolean cull, @org.jetbrains.annotations.Nullable Boolean glass) {
        for (FishMesh.Part part : mesh.parts) {
            if (glass != null && glass != part.glass()) continue;
            if (glass != null && !glass)
                part.draw(pose.last(), buffers.getBuffer(cull ? RenderType.entityCutout(part.texture()) : RenderType.entityCutoutNoCull(part.texture())), light);
            else
                part.draw(pose.last(), buffers.getBuffer(cull ? RenderType.itemEntityTranslucentCull(part.texture()) : RenderType.entityTranslucent(part.texture())), light);
        }
    }
}
