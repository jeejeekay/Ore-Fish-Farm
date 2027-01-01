package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.block.TankBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws an aquarium's fish, once per aquarium (from its controller block), as the mob from each bucket (or the
 * bucket's own sprite if it has no mob), with the mob's own swim animation.
 * <p>Where each fish swims is {@link SwimPaths} (2.29.0): a loop per fish, fitted once per aquarium shape and fish
 * size so the fish's centre, nose and tail always stay inside the glass, over the floor and clear of the corner
 * rocks, and timed so it never turns faster than its style allows (sharp turns are a stop and a turn on the spot).
 * The fish faces along its loop; nothing is clamped by which way it faces (the old per-frame clamp fed back into
 * the heading and made fish twitch in corners).
 * Swim styles, by item tag on the fish's species (any mod or pack can add to them):
 * <ul>
 *   <li>normal: wanders between blocks, now and then running along the glass;</li>
 *   <li>{@code #orefishfarm:bottom_feeders}: grazes the bottom layer along the clear lanes between the corner rocks,
 *       resting now and then, and every so often lifts off to swim about the lower water before settling again;</li>
 *   <li>{@code #orefishfarm:fast_swimmers}: quick laps round the outside (or, where a lap won't fit, a quick
 *       wander).</li>
 * </ul>
 * {@code #orefishfarm:crawlers} (snails) don't swim: they creep over the floor and glass along {@link SnailPaths}.
 * Loops are cached per aquarium shape, so a frame only evaluates a spline per fish. At most 24 fish are drawn per
 * aquarium, and none past 32 blocks.
 */
public class AquariumRenderer implements BlockEntityRenderer<TankBlockEntity, AquariumRenderer.State> {
    private static final float SIZE_ALONE = 0.5F, SIZE_PAIR = 0.38F, SIZE_ROAM = 0.45F;
    private static final int MAX_FISH = 24;
    private static final double CRAWL_GAP = 1 / 256.0;
    private static final double MAX_DIST = 32;
    private static final Map<BlockPos, SwimPaths> CACHE = new HashMap<>();
    private static final Map<SwimPaths, Map<String, SnailPaths>> CRAWLS = new java.util.WeakHashMap<>();
    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> BOTTOM_FEEDERS =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("orefishfarm", "bottom_feeders"));
    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> FAST_SWIMMERS =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("orefishfarm", "fast_swimmers"));
    static final int NORMAL = SwimPaths.NORMAL, BOTTOM = SwimPaths.BOTTOM, FAST = SwimPaths.FAST;

    private static ItemStack species(ItemStack bucket) {
        IGoByJake.orefishfarm.data.FishData.Fish d = IGoByJake.orefishfarm.data.FishData.fish(bucket);
        return d == null ? bucket : new ItemStack(d.item());
    }

    /** A snail: its foot flat on the floor or glass, whichever way up that is. Slow species crawl slower too. */
    private static void crawl(SwimPaths tank, int fish, int home, ItemStack bucket, Entity mob, float size, Level level, float phase, double time, float partial, BlockPos origin, PoseStack pose, Brush buffers, int lit) {
        float sc = size / Math.max(0.2F, Math.max(mob.getBbWidth(), mob.getBbHeight()));
        double half = mob instanceof IGoByJake.orefishfarm.entity.OreFish f ? OreFishRenderer.halfLength(f) * sc : size / 2;
        double fit = Math.max(0.05, Math.round(half * 100) / 100.0);
        SnailPaths path = CRAWLS.computeIfAbsent(tank, k -> new HashMap<>()).computeIfAbsent(fish + "/" + home + "/" + fit, k -> new SnailPaths(tank, fish, home, fit));
        double[] a = path.at(time / Math.sqrt(IGoByJake.orefishfarm.data.FishData.slow(species(bucket).getItem())));
        pose.pushPose();
        pose.translate(a[0] - origin.getX(), a[1] - origin.getY(), a[2] - origin.getZ());
        // model x = forward, y = up from the surface, z = forward x up
        org.joml.Matrix3f m = new org.joml.Matrix3f((float) a[3], (float) a[4], (float) a[5], (float) a[6], (float) a[7], (float) a[8],
                (float) (a[4] * a[8] - a[5] * a[7]), (float) (a[5] * a[6] - a[3] * a[8]), (float) (a[3] * a[7] - a[4] * a[6]));
        pose.mulPose(m.getNormalizedRotation(new org.joml.Quaternionf()));
        // draw() centres the hitbox; a crawler's foot is at its bottom. Held a sixteenth of a pixel off the surface: the glass,
        // the liquid against it and the foot would all be on one plane, and flicker.
        pose.translate(0, mob.getBbHeight() * sc / 2 + CRAWL_GAP, 0);
        draw(bucket, mob, size, level, phase, partial, pose, buffers, lit);
        pose.popPose();
    }

    /** The swim style for the fish in this bucket, from its species' tags. */
    private static int style(ItemStack bucket) {
        ItemStack species = species(bucket);
        if (species.is(BOTTOM_FEEDERS)) return BOTTOM;
        if (species.is(FAST_SWIMMERS)) return FAST;
        return NORMAL;
    }

    public AquariumRenderer(BlockEntityRendererProvider.Context ctx) {}

    /** A well-spread offset per fish, so neighbours never move in step. */
    private static float phase(BlockPos p, int slot) {
        int h = (p.hashCode() * 31 + slot) * 0x9E3779B9;
        return ((h >>> 8) & 0xFFFF) / 65536F * Mth.TWO_PI * 4;
    }

    private static void draw(ItemStack bucket, @org.jetbrains.annotations.Nullable Entity mob, float size, Level level, float phase, float partial, PoseStack pose, Brush buffers, int lit) {
        if (mob != null) {
            FishLook.render(mob, size, level.getGameTime() + (long) (phase * 40), partial, pose, buffers, lit);
        } else {
            pose.scale(size, size, size);
            buffers.item(bucket, ItemDisplayContext.FIXED, lit, pose, level);
        }
    }

    /** The aquarium being drawn; its fish are placed when it is submitted, the same frame. */
    public static class State extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState {
        TankBlockEntity tank;
        float partial;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TankBlockEntity be, State state, float partial, Vec3 camera, @org.jetbrains.annotations.Nullable net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, camera, breaking);
        state.tank = be;
        state.partial = partial;
    }

    @Override
    public void submit(State state, PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector out, net.minecraft.client.renderer.state.CameraRenderState camera) {
        if (state.tank != null) fish(state.tank, state.partial, pose, new Brush(out, camera));
    }

    private void fish(TankBlockEntity be, float partial, PoseStack pose, Brush buffers) {
        Level level = be.getLevel();
        if (level == null || !be.isController()) return;
        List<BlockPos> members = be.members();
        if (members.isEmpty()) members = List.of(be.getBlockPos());
        double time = (level.getGameTime() + partial) / 20.0;
        BlockPos origin = be.getBlockPos();
        SwimPaths paths = CACHE.get(origin);
        if (paths == null || paths.hash != blocks(members).hashCode()) {
            if (CACHE.size() > 512) CACHE.clear();
            paths = new SwimPaths(blocks(members));
            CACHE.put(origin.immutable(), paths);
        }
        boolean lone = members.size() == 1;
        int drawn = 0;
        for (int m = 0; m < members.size() && drawn < MAX_FISH; m++) {
            if (!(level.getBlockEntity(members.get(m)) instanceof TankBlockEntity t)) continue;
            boolean pair = lone && !t.fishStack(0).isEmpty() && !t.fishStack(1).isEmpty();
            for (int s = 0; s < TankBlockEntity.FISH && drawn < MAX_FISH; s++) {
                ItemStack bucket = t.fishStack(s);
                if (bucket.isEmpty()) continue;
                int style = style(bucket);
                float base = lone ? (pair ? SIZE_PAIR : SIZE_ALONE) : SIZE_ROAM;
                Entity mob = FishLook.mob(bucket);
                float size = mob == null ? base : FishLook.tankSize(mob, base, lone);
                size *= FishLook.ageSize(bucket);
                if (mob != null && IGoByJake.orefishfarm.data.FishData.crawls(species(bucket))) {
                    int lit = LevelRenderer.getLightColor(level, members.get(m));
                    crawl(paths, m * TankBlockEntity.FISH + s, m, bucket, mob, size, level, phase(members.get(m), s), time, partial, origin, pose, buffers, lit);
                    drawn++;
                    continue;
                }
                // built in the background the first time (a new or changed aquarium): drawn from the next frame on
                SwimPaths.Path path = paths.pathOrNull(m * TankBlockEntity.FISH + s, m, style, body(mob, size));
                if (path == null) continue;
                double[] at = path.at(time), h = path.heading(time);
                Vec3 p = new Vec3(at[0], at[1], at[2]);
                float yaw = (float) Math.atan2(-h[2], h[0]);
                float pitch = (float) Math.asin(Mth.clamp(h[1], -1, 1));
                int lit = LevelRenderer.getLightColor(level, BlockPos.containing(p));
                float phase = phase(members.get(m), s);
                pose.pushPose();
                pose.translate(p.x - origin.getX(), p.y - origin.getY(), p.z - origin.getZ());
                pose.mulPose(Axis.YP.rotation(yaw));
                pose.mulPose(Axis.ZP.rotation(pitch));
                pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin((float) time * 1.1F + phase) * 4F));
                draw(bucket, mob, size, level, phase, partial, pose, buffers, lit);
                pose.popPose();
                drawn++;
            }
        }
    }

    private static List<SwimPaths.B> blocks(List<BlockPos> members) {
        List<SwimPaths.B> out = new ArrayList<>(members.size());
        for (BlockPos b : members) out.add(new SwimPaths.B(b.getX(), b.getY(), b.getZ()));
        return out;
    }

    /**
     * The size the loop must fit, from how the mob is drawn: its model's length (the hitbox fitted to {@code size},
     * undone by its modelSizeFixes entry), its drawn height, and a width of about a third of its length.
     */
    private static SwimPaths.Body body(@org.jetbrains.annotations.Nullable Entity mob, float size) {
        if (mob == null) return new SwimPaths.Body(size * 0.5, size * 0.2, size * 0.3);
        float sc = size / Math.max(0.2F, Math.max(mob.getBbWidth(), mob.getBbHeight()));
        double halfLen = Math.min(0.45, 0.5 * size / Math.max(0.3F, FishLook.modelFix(mob)));
        double halfHt = Math.min(0.3, 0.5 * mob.getBbHeight() * sc);
        return new SwimPaths.Body(halfLen, Mth.clamp(halfLen * 0.3, 0.04, 0.12), halfHt);
    }

    @Override
    public boolean shouldRender(TankBlockEntity be, Vec3 camera) {
        if (!be.isController()) return false;
        AABB box = be.bounds();
        double x = Mth.clamp(camera.x, box.minX, box.maxX), y = Mth.clamp(camera.y, box.minY, box.maxY), z = Mth.clamp(camera.z, box.minZ, box.maxZ);
        return camera.distanceToSqr(x, y, z) < MAX_DIST * MAX_DIST;
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    /**
     * The box the aquarium is drawn in: the whole aquarium for its controller. NeoForge asks the renderer for this (it
     * overrides NeoForge's renderer hook, so no @Override: plain Minecraft has no such method).
     */
    public net.minecraft.world.phys.AABB getRenderBoundingBox(IGoByJake.orefishfarm.block.TankBlockEntity tank) {
        return tank.renderBounds();
    }
}
