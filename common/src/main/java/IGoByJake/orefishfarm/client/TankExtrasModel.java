package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.block.TankBlock;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.block.TankGeometry;
import IGoByJake.orefishfarm.block.TankLook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The fish tank's block model, shared by each loader's own model class: the block state's own parts (the 3 px base,
 * the floor, its decor), the Charge Harvester's tower in the one block of a power aquarium that holds it
 * ({@link TankBlockEntity#modelCoil}), plus all of the glass and liquid, which {@link TankGeometry} works out from the
 * block's shape ({@link TankBlockEntity#modelShape}). The walls' outer faces are on the tripwire layer (or what stands in for it, see {@link GlassMode}), which always draws after the
 * translucent layer, so the outside of the glass is over everything behind it from every angle and never hides
 * it. The glass seen from inside or across the tank (inner faces, the top outline, steps' undersides, corner
 * pieces) is on the translucent layer with the liquid. (All on tripwire, the front glass sometimes drew first and
 * hid the far walls' edges, depending on Minecraft's occasional re-sort: 2.26.4.) Outer faces are culled against
 * solid neighbours, so nothing ever shares their plane. Baked once per shape and look.
 */
public final class TankExtrasModel {
    private static final FaceBakery BAKERY = new FaceBakery();
    private static final ResourceLocation MODEL = new ResourceLocation("orefishfarm", "block/fish_tank_glass");
    /** Per shape and look: [layer 0 = tripwire (outer glass), 1 = translucent (liquid, inner glass)][cull side, 6 = none] */
    private static final Map<Long, List<BakedQuad>[][]> CACHE = new ConcurrentHashMap<>();
    private static final Direction[] DIRS = Direction.values();

    private TankExtrasModel() {}

    /** How solid a tank's lava is, 0 to 255: about 40%, so its fish can be seen (it was 70%, 0xB4). */
    private static final int LAVA = 0x68;
    /** How much of its own strength the water of tanks and pipes is drawn with, 0 to 255: three quarters (the game's picture of it is see-through already). */
    private static final int WATER = 0xBF;

    /** The Charge Harvester's tower, drawn only in the block that holds it (model data COIL). */
    public static final ResourceLocation COIL = new ResourceLocation("orefishfarm", "block/tank/power_coil");

    /** The coil model (the glass and liquid are built in code). */
    public static void registerModels(java.util.function.Consumer<ResourceLocation> add) {
        add.accept(COIL);
    }

    public static void clearCache() {
        CACHE.clear();
        PIPE_WATER.clear();
    }

    /**
     * The glass and liquid quads for a block of this shape ({@link TankBlockEntity#modelShape}, or a lone block's
     * from its state when unknown): {@code [0]} the outer glass (tripwire layer), {@code [1]} the liquid and inner
     * glass (translucent layer); each by cull side, index 6 for none. Shared: don't change the lists.
     */
    public static List<BakedQuad>[][] quads(BlockState state, @org.jetbrains.annotations.Nullable Integer shape) {
        int s = shape == null || (shape & TankGeometry.KNOWN) == 0 ? lone(state) : shape;
        TankLook look = state.getValue(TankBlock.LOOK);
        return CACHE.computeIfAbsent(((long) look.ordinal() << 32) | (s & 0xFFFFFFFFL), k -> bake(s, look));
    }

    public static List<BakedQuad> concat(List<BakedQuad> a, List<BakedQuad> b) {
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        List<BakedQuad> out = new ArrayList<>(a.size() + b.size());
        out.addAll(a);
        out.addAll(b);
        return out;
    }

    /** No model data (an item frame, a piston): go by the block state's own joins. */
    private static int lone(BlockState state) {
        int s = TankGeometry.KNOWN;
        Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int i = 0; i < 4; i++) if (state.getValue(TankBlock.side(sides[i]))) s |= TankGeometry.joined(i);
        if (state.getValue(TankBlock.UP)) s |= TankGeometry.UP;
        if (state.getValue(TankBlock.DOWN)) s |= TankGeometry.DOWN;
        return s;
    }

    /** A guess for a renderer that never says where the block is: whatever lies between two joined sides is a tank as well. */
    public static int guess(BlockState state) {
        int s = lone(state);
        boolean up = state.getValue(TankBlock.UP);
        for (int i = 0; i < 4; i++) {
            if ((s & TankGeometry.joined(i)) == 0) continue;
            if (up) s |= TankGeometry.joinedAbove(i);
            for (int e = 0; e < 4; e++) {
                if ((i + e) % 2 == 0 || (s & TankGeometry.joined(e)) == 0) continue; // only the two sides next to it
                s |= TankGeometry.diagonal(i, e);
                if (up) s |= TankGeometry.diagonalAbove(i, e);
            }
        }
        return s;
    }

    // ------------------------------------------------------------------ baking

    private static TextureAtlasSprite sprite(String id) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(new ResourceLocation(id));
    }

    @SuppressWarnings("unchecked")
    private static List<BakedQuad>[][] bake(int shape, TankLook look) {
        List<BakedQuad>[][] out = new List[2][7];
        for (int l = 0; l < 2; l++) for (int k = 0; k < 7; k++) out[l][k] = new ArrayList<>();
        String liquid = switch (look) {
            case LAVA -> "minecraft:block/lava_still";
            case VOID -> "orefishfarm:block/tank_void";
            default -> "minecraft:block/water_still";
        };
        TextureAtlasSprite fill = sprite(liquid);
        List<BakedQuad> liquids = new ArrayList<>();
        List<TankGeometry.Face> faces = TankGeometry.faces(shape);
        for (TankGeometry.Face f : faces) {
            Direction dir = DIRS[f.dir];
            float[] uv = defaultUv(dir, f.from, f.to);
            TextureAtlasSprite sp;
            int tint = -1;
            boolean shade = true;
            if (f.glass) {
                int mask = mask(dir, f.fades);
                sp = sprite("orefishfarm:block/tank_glass_" + mask);
                window(uv, mask);
            } else {
                sp = fill;
                if (look == TankLook.WATER) tint = 0;
                if (look == TankLook.LAVA) shade = false;
            }
            Direction cull = f.cull ? dir : null;
            if (dir.getAxis() != Direction.Axis.Y && GlassMode.NOW == GlassMode.SORTED) {
                List<BakedQuad> to = out[f.glass && f.cull ? 0 : 1][cull == null ? 6 : cull.ordinal()];
                int first = to.size();
                cut(f, faces, uv, sp, dir, cull, tint, shade, to);
                if (!f.glass && look != TankLook.VOID) for (int n = first; n < to.size(); n++) to.set(n, withAlpha(to.get(n), look == TankLook.LAVA ? LAVA : WATER));
                continue;
            }
            BakedQuad q = quad(f.from, f.to, uv, sp, dir, cull, tint, shade);
            if (f.glass && (f.cull || dir == Direction.UP)) q = GlassMode.glass(q); // the walls' outside and the outline on top
            if (f.glass && !f.cull && dir == Direction.UP && GlassMode.NOW == GlassMode.ON_WATER) q = GlassMode.lean(q);
            if (!f.glass && look != TankLook.VOID) q = withAlpha(q, look == TankLook.LAVA ? LAVA : WATER);
            out[f.glass && f.cull ? 0 : 1][cull == null ? 6 : cull.ordinal()].add(q);
            if (!f.glass) liquids.add(q);
        }
        if (GlassMode.NOW == GlassMode.ON_WATER) {
            List<BakedQuad> glass = new ArrayList<>();
            for (int k = 0; k < 7; k++) {
                glass.addAll(out[0][k]);
                out[0][k].clear();
            }
            out[0][6].addAll(GlassOnWater.glass(glass, liquids)); // (no cull side: it has to come after the liquid)
        }
        for (int l = 0; l < 2; l++) for (int k = 0; k < 7; k++) out[l][k] = List.copyOf(out[l][k]);
        return out;
    }

    /**
     * Lines a glass texture up with its face: along an axis with a fade at only one end, the texture's fading end
     * goes on that edge; with fades at both ends, the whole texture spans the face (a face across a whole block
     * keeps Minecraft's own uv, so the fades land on the block's edges); with none, the block's own uv.
     */
    private static void window(float[] uv, int mask) {
        for (int axis = 0; axis < 2; axis++) {
            int a = axis * 1, lo = mask >> (axis * 2) & 1, hi = mask >> (axis * 2 + 1) & 1;
            float u0 = uv[a], u1 = uv[a + 2], len = Math.abs(u1 - u0);
            boolean flipped = u1 < u0;
            float min, max;
            if (lo == 1 && hi == 0) { min = 0; max = len; }
            else if (hi == 1 && lo == 0) { min = 16 - len; max = 16; }
            else if (lo == 1) { min = 0; max = 16; }
            else continue;
            uv[a] = flipped ? max : min;
            uv[a + 2] = flipped ? min : max;
        }
    }

    /**
     * A wall's glass or liquid, cut where any outer glass or liquid on that side of the block begins or ends: sorted by the
     * middle of each quad, each piece of glass needs a piece of liquid of the same size right behind it, or the liquid goes
     * missing at some angles. (With only the glass cut, that still happened where a tower stands beside a shorter one.)
     */
    private static void cut(TankGeometry.Face f, List<TankGeometry.Face> faces, float[] uv, TextureAtlasSprite sprite, Direction dir, @org.jetbrains.annotations.Nullable Direction cull, int tint, boolean shade, List<BakedQuad> out) {
        int flat = dir.getAxis().ordinal(), a = flat == 0 ? 2 : 0, b = 1; // walls only: a = along the wall, b = up
        java.util.TreeSet<Float> as = new java.util.TreeSet<>(List.of(f.from[a], f.to[a])), bs = new java.util.TreeSet<>(List.of(f.from[b], f.to[b]));
        for (TankGeometry.Face w : faces) {
            if (w.glass && !w.cull || DIRS[w.dir].getAxis() != dir.getAxis() || w.from[flat] < 8 != f.from[flat] < 8) continue;
            for (float x : new float[]{w.from[a], w.to[a]}) if (x > f.from[a] && x < f.to[a]) as.add(x);
            for (float x : new float[]{w.from[b], w.to[b]}) if (x > f.from[b] && x < f.to[b]) bs.add(x);
        }
        float[] whole = defaultUv(dir, f.from, f.to);
        for (float a0 = as.first(); a0 < as.last(); a0 = as.higher(a0)) {
            for (float b0 = bs.first(); b0 < bs.last(); b0 = bs.higher(b0)) {
                float[] from = f.from.clone(), to = f.to.clone();
                from[a] = a0;
                to[a] = as.higher(a0);
                from[b] = b0;
                to[b] = bs.higher(b0);
                // the same part of the texture this piece had on the whole face
                float[] own = defaultUv(dir, from, to), at = new float[4];
                for (int i = 0; i < 4; i++) {
                    int x = i & 1;
                    at[i] = uv[x] + (own[i] - whole[x]) / (whole[x + 2] - whole[x]) * (uv[x + 2] - uv[x]);
                }
                out.add(quad(from, to, at, sprite, dir, cull, tint, shade));
            }
        }
    }

    private static BakedQuad quad(float[] from, float[] to, float[] uv, TextureAtlasSprite sp, Direction dir, @org.jetbrains.annotations.Nullable Direction cull, int tint, boolean shade) {
        BlockElementFace face = new BlockElementFace(cull, tint, "", new BlockFaceUV(uv, 0));
        return BAKERY.bakeQuad(new Vector3f(from[0], from[1], from[2]), new Vector3f(to[0], to[1], to[2]), face, sp, dir, BlockModelRotation.X0_Y0, null, shade, MODEL);
    }

    private static final Map<BakedQuad, BakedQuad> PIPE_WATER = new ConcurrentHashMap<>();

    /** A quad of a pipe's model as it is drawn: its water as see-through as the tanks', the rest as it is. */
    public static BakedQuad pipeWater(BakedQuad q) {
        return q.getSprite().contents().name().getPath().equals("block/water_still") ? PIPE_WATER.computeIfAbsent(q, k -> withAlpha(k, WATER)) : q;
    }

    /** A quad made see-through. */
    private static BakedQuad withAlpha(BakedQuad q, int alpha) {
        int[] v = q.getVertices().clone();
        int stride = v.length / 4;
        for (int i = 0; i < 4; i++) v[i * stride + 3] = (alpha << 24) | 0xFFFFFF;
        return new BakedQuad(v, q.getTintIndex(), q.getDirection(), q.getSprite(), q.isShade());
    }

    /** Minecraft's own uv for a face of a box (what a JSON model gets when it gives none). */
    private static float[] defaultUv(Direction d, float[] f, float[] t) {
        return switch (d) {
            case DOWN -> new float[]{f[0], 16 - t[2], t[0], 16 - f[2]};
            case UP -> new float[]{f[0], f[2], t[0], t[2]};
            case NORTH -> new float[]{16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]};
            case SOUTH -> new float[]{f[0], 16 - t[1], t[0], 16 - f[1]};
            case WEST -> new float[]{f[2], 16 - t[1], t[2], 16 - f[1]};
            case EAST -> new float[]{16 - t[2], 16 - t[1], 16 - f[2], 16 - f[1]};
        };
    }

    /**
     * The glass texture for these fading edges: tank_glass_&lt;mask&gt; has the fade on its u-min (1), u-max (2), v-min
     * (4) and v-max (8) edges. Which world direction each texture edge faces depends on the face (Minecraft's uv).
     */
    private static int mask(Direction d, int fades) {
        // per face: the directions its u-min, u-max, v-min, v-max edges face
        Direction[] e = switch (d) {
            case UP -> new Direction[]{Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH};
            case DOWN -> new Direction[]{Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH};
            case NORTH -> new Direction[]{Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN};
            case SOUTH -> new Direction[]{Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN};
            case WEST -> new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN};
            case EAST -> new Direction[]{Direction.SOUTH, Direction.NORTH, Direction.UP, Direction.DOWN};
        };
        int m = 0;
        for (int k = 0; k < 4; k++) if ((fades & (1 << e[k].ordinal())) != 0) m |= 1 << k;
        return m;
    }
}
