package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.FishBucketItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MobBucketItem;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws whatever mob is in a fish bucket: our Fish Buckets (the species' mob), vanilla buckets (cod, axolotl,
 * tropical fish with its pattern) and any mod's mob bucket. One copy of each mob is kept per bucket and posed by
 * the tank: no AI and no ticking, only its age is set before each draw so its own swim animation (tail, fins) plays.
 */
public final class FishLook {
    private static final Map<String, Entity> CACHE = new HashMap<>();

    private FishLook() {}

    /** A newborn is drawn at this part of its species' size. */
    public static final float NEWBORN_SIZE = 0.5F;

    /** How big this fish is drawn next to a grown one: newborns are half size. */
    public static float ageSize(ItemStack fish) {
        return IGoByJake.orefishfarm.data.FishGenes.isNewborn(fish) ? NEWBORN_SIZE : 1F;
    }

    /** Numbers for the mobs shown in tanks, buckets and pipes: below zero, where the world's own never are. */
    private static int shownId = -1000;

    /** The mob in this bucket (or the mob a tank's fish, a plain fish item with stats, is), posed and ready to draw; null if there is none. */
    @Nullable
    public static Entity mob(ItemStack bucket) {
        var level = Minecraft.getInstance().level;
        if (level == null || bucket.isEmpty()) return null;
        String key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(bucket.getItem()) + "|" + IGoByJake.orefishfarm.data.StackData.bucketTag(bucket) + bucket.getComponentsPatch().hashCode();
        Entity e = CACHE.get(key);
        if (e != null && e.level() == level) return e;
        if (CACHE.size() > 256) CACHE.clear();
        if (IGoByJake.orefishfarm.data.FishData.isLive(bucket)) bucket = IGoByJake.orefishfarm.data.FishData.scooped(bucket);
        EntityType<?> type = typeOf(bucket);
        if (type == null) return null;
        e = type.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
        if (e == null) return null;
        e.setId(--shownId); // it never joins the world, which is what gives a mob its number (since 26.2), and drawing one asks for it
        CompoundTag tag = IGoByJake.orefishfarm.data.StackData.bucketTag(bucket);
        if (e instanceof Bucketable b && !tag.isEmpty()) b.loadFromBucketTag(tag);
        // Since 1.21.5 a tropical fish's pattern and colours, an axolotl's colour and a salmon's size are parts of the bucket of their own.
        if (!(e instanceof IGoByJake.orefishfarm.entity.OreFish)) e.applyComponentsFromItemStack(bucket);
        // Pufferfish are shown fully puffed (their big model; the hitbox grows with it).
        if (e instanceof net.minecraft.world.entity.animal.fish.Pufferfish p) p.setPuffState(2);
        e.refreshDimensions(); // big species (fish file "scale") are fitted by their scaled hitbox
        e.setYRot(0);
        e.setXRot(0);
        // Count as in water, so fish renderers don't lay the mob on its side as if it were flopping on land.
        try {
            IGoByJake.orefishfarm.platform.Platform.get().setTouchingWater(e, true);
        } catch (Exception ignored) {
        }
        if (e instanceof LivingEntity l) {
            l.yBodyRot = 0;
            l.yHeadRot = 0;
            l.yBodyRotO = 0;
            l.yHeadRotO = 0;
        }
        CACHE.put(key, e);
        return e;
    }

    @Nullable
    private static EntityType<?> typeOf(ItemStack bucket) {
        {
            var species = FishBucketItem.species(bucket);
            if (species != null) {
                Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(species);
                if (id == null) return null;
                // The species' own mob, or the shared data fish (it takes its species from the bucket).
                return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(id) ? net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(id) : IGoByJake.orefishfarm.Registry.DATA_FISH_MOB.get();
            }
        }
        if (bucket.getItem() instanceof MobBucketItem mb) return IGoByJake.orefishfarm.platform.Platform.get().bucketMob(mb);
        return null;
    }

    /**
     * How long this mob is drawn in a tank whose normal fish size is {@code base} (blocks): relative to a cod by
     * (adult size / referenceSize) ^ sizePower, between minSize and the tank's maximum, then times any sizeOverrides
     * entry and the mob's baby scale (so babies stay smaller). See the tank_display config section.
     */
    public static float tankSize(Entity e, float base, boolean lone) {
        float scale = e instanceof LivingEntity l ? l.getScale() : 1F;
        float adult = Math.max(e.getBbWidth(), e.getBbHeight()) / Math.max(0.05F, scale);
        double rel = Math.pow(Math.max(0.01, adult) / IGoByJake.orefishfarm.Config.TANK_REFERENCE_SIZE.get(), IGoByJake.orefishfarm.Config.TANK_SIZE_POWER.get());
        double max = lone ? IGoByJake.orefishfarm.Config.TANK_MAX_LONE.get() : IGoByJake.orefishfarm.Config.TANK_MAX_JOINED.get();
        double d = net.minecraft.util.Mth.clamp(base * rel, Math.min(IGoByJake.orefishfarm.Config.TANK_MIN.get(), max), max);
        var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        if (id != null) d *= IGoByJake.orefishfarm.Config.tankSizeOverride(id.toString());
        return (float) (d * scale);
    }

    /** This mob's modelSizeFixes multiplier (1 if none): about hitbox length / model length. */
    public static float modelFix(Entity e) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return id == null ? 1F : IGoByJake.orefishfarm.Config.tankSizeOverride(id.toString());
    }

    /**
     * The hitbox size this mob is fitted to in a Pipe Tank (see {@link #render}), for a pipe whose biggest fish is
     * {@code max}: the tank's sizing relative to a cod (tank_display referenceSize and sizePower), capped at max and
     * at least half of it, then the modelSizeFixes entry (so a mob's model, not its hitbox, is what fits) and the
     * baby scale.
     */
    public static float pipeSize(Entity e, float max) {
        float scale = e instanceof LivingEntity l ? l.getScale() : 1F;
        float adult = Math.max(e.getBbWidth(), e.getBbHeight()) / Math.max(0.05F, scale);
        double rel = Math.pow(Math.max(0.01, adult) / IGoByJake.orefishfarm.Config.TANK_REFERENCE_SIZE.get(), IGoByJake.orefishfarm.Config.TANK_SIZE_POWER.get());
        double d = net.minecraft.util.Mth.clamp(max * rel, max * 0.5, max);
        var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        if (id != null) d *= IGoByJake.orefishfarm.Config.tankSizeOverride(id.toString());
        return (float) (d * Math.min(1F, scale));
    }

    /** While a tank's or pipe's fish is drawn: it isn't an entity of the level, but it is in the world, not on a screen. */
    static boolean inWorld;

    /**
     * Draws the mob centred on the current pose origin, side-on (its length along x), its hitbox's longest side
     * fitted to {@code size} (from {@link #tankSize}).
     */
    public static void render(Entity e, float size, long age, float partial, PoseStack pose, Brush buffers, int light) {
        e.tickCount = (int) age;
        EntityRenderDispatcher d = Minecraft.getInstance().getEntityRenderDispatcher();
        float big = Math.max(e.getBbWidth(), e.getBbHeight());
        float sc = size / Math.max(0.2F, big);
        pose.pushPose();
        pose.scale(sc, sc, sc);
        pose.translate(0, -e.getBbHeight() / 2, 0);
        // Mobs face +z at yaw 0; turn them side-on.
        pose.mulPose(Axis.YP.rotationDegrees(90));
        net.minecraft.client.renderer.entity.state.EntityRenderState look;
        inWorld = true;
        try {
            look = d.extractEntity(e, partial);
        } finally {
            inWorld = false;
        }
        plain(look, light);
        d.submit(look, buffers.camera(), 0, 0, 0, pose, buffers.out());
        pose.popPose();
    }

    /** Just the mob: lit like this, with no shadow, name, outline or hitbox. */
    static void plain(net.minecraft.client.renderer.entity.state.EntityRenderState look, int light) {
        look.lightCoords = light;
        look.outlineColor = 0;
        look.shadowPieces.clear();
        look.nameTag = null;
    }
}
