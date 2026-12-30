package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.platform.ClientPlatform;

/**
 * How the outer glass of tanks and pipes gets drawn after the water behind it. Minecraft has a layer for that
 * (tripwire). Performance mods that replace its terrain drawing don't: Embeddium draws that layer's faces solid, before
 * water and fish; Sodium puts them among the see-through ones.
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
    ON_WATER;

    public static final GlassMode NOW = ClientPlatform.get().glassMode();
}
