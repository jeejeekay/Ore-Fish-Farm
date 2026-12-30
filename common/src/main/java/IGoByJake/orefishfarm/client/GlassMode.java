package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.platform.ClientPlatform;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;

/**
 * How the outer glass of tanks and pipes gets drawn after the water behind it. Minecraft has a layer for that
 * (tripwire). Performance mods that replace its terrain drawing don't: Embeddium and Sodium 0.5 draw that layer's faces
 * solid, before water and fish; Sodium 0.6 and later put them among the see-through ones.
 */
public enum GlassMode {
    /** Plain Minecraft: on the tripwire layer. */
    OWN_LAYER,
    /** On the translucent layer with the water, for a renderer that sorts the two exactly (Sodium 0.6 and later). */
    SORTED,
    /**
     * On the translucent layer and, over water, on the water's own surface ({@link GlassOnWater}). For Embeddium: it only
     * sorts again after a block's walk (and not at all on Minecraft 1.20.6 or with its sorting switched off).
     */
    ON_WATER,
    /**
     * On the translucent layer, for a renderer that doesn't sort it (Sodium 0.5). It draws faces that don't lie
     * straight along an axis after all others, so the glass leans a third of a degree.
     */
    LAST;

    public static final GlassMode NOW = ClientPlatform.get().glassMode();

    private static final float LEAN = 0.0056F;

    /** This glass face as {@link #NOW} needs it. */
    public static BakedQuad glass(BakedQuad q) {
        return NOW == LAST ? lean(q) : q;
    }

    /** The face with its upper (or eastern) end moved a hair inwards: Embeddium and Sodium 0.5 draw those last if they don't sort. */
    static BakedQuad lean(BakedQuad q) {
        Direction d = q.getDirection();
        int flat = d.getAxis().ordinal(), along = flat == 1 ? 0 : 1; // x, y, z = 0, 1, 2
        int[] v = q.getVertices().clone();
        int stride = v.length / 4;
        float from = Float.MAX_VALUE;
        for (int i = 0; i < 4; i++) from = Math.min(from, Float.intBitsToFloat(v[i * stride + along]));
        for (int i = 0; i < 4; i++) {
            float in = (Float.intBitsToFloat(v[i * stride + along]) - from) * LEAN;
            v[i * stride + flat] = Float.floatToRawIntBits(Float.intBitsToFloat(v[i * stride + flat]) - in * d.getAxisDirection().getStep());
        }
        return new BakedQuad(v, q.getTintIndex(), d, q.getSprite(), q.isShade());
    }
}
