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
    /** On the translucent layer with the water, for a renderer that sorts it by distance (Embeddium, Sodium). */
    SORTED;

    public static final GlassMode NOW = ClientPlatform.get().glassMode();

}
