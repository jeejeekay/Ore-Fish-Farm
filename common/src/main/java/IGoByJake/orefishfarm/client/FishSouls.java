package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.data.FishData;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The soul of a fish taken out of its slot without its bucket: its item picture in grey, rising out of the slot,
 * rippling from side to side like smoke and breaking up pixel by pixel from the top down. One per open tank or pipe screen. Works for any mod's fish, from its item's own texture.
 */
final class FishSouls {
    private static final long LIFE = 1800;
    private static final int RISE = 46;
    /** The order the pixels go in (an even 4x4 pattern). */
    private static final int[] DITHER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

    private record Soul(Picture pic, int x, int y, long born) {}

    private final List<Soul> souls = new ArrayList<>();
    /** An item's picture in light greys, {@code size} pixels square. Drawn pixel by pixel: it is only a handful of squares. */
    private record Picture(int size, int[] pixels) {}

    private final Map<ResourceLocation, Picture> grey = new HashMap<>();

    /** Runs a click on a fish slot; if it took the live fish out dead, its soul leaves from there (screen position). */
    void click(Slot slot, ItemStack carried, ClickType type, int x, int y, Runnable click) {
        ItemStack fish = slot.getItem().copy();
        boolean bucket = type == ClickType.PICKUP && !carried.isEmpty(); // the only way out alive
        click.run();
        if (bucket || !FishData.isLive(fish) || slot.hasItem()) return;
        Picture pic = picture(fish);
        if (pic != null) this.souls.add(new Soul(pic, x, y, Util.getMillis()));
    }

    void render(GuiGraphics g) {
        if (this.souls.isEmpty()) return;
        long now = Util.getMillis();
        this.souls.removeIf(s -> now - s.born >= LIFE);
        g.pose().pushPose();
        g.pose().translate(0, 0, 350); // over the items and the one in the hand
        for (Soul s : this.souls) draw(g, s, (now - s.born) / (float) LIFE);
        g.pose().popPose();
    }

    /** One soul at {@code t} of its life (0 to 1). */
    private static void draw(GuiGraphics g, Soul s, float t) {
        int n = s.pic.size;
        float swing = Math.min(1, t * 4);
        g.pose().pushPose();
        g.pose().translate(s.x + 3 * swing * Mth.sin(t * Mth.PI * 4), s.y - RISE * (0.35F * (1 - (1 - t) * (1 - t)) + 0.65F * t), 0);
        g.pose().scale(16F / n, 16F / n, 1);
        for (int y = 0; y < n; y++) {
            float down = y / (n - 1F);
            // how much of this row is gone: the top rows go first
            float gone = ((t - 0.08F) / 0.827F * 1.55F - down * 0.55F) / 0.9F;
            // whole pixels, so the pattern stays even while the rows slide
            int ripple = Math.round(2.2F * n / 16 * swing * (1 - down * 0.375F) * Mth.sin(t * Mth.PI * 5 + down * 8.25F));
            for (int x = 0; x < n; x++) {
                int c = s.pic.pixels[y * n + x], a = (c >>> 24) * 215 / 255;
                if (a < 50 || (DITHER[(y & 3) * 4 + (x + ripple & 3)] + 0.5F) / 16 < gone) continue;
                g.fill(x + ripple, y, x + ripple + 1, y + 1, a << 24 | c & 0xFFFFFF);
            }
        }
        g.pose().popPose();
    }

    /** The fish's item texture in light greys (made once per screen). */
    @Nullable
    private Picture picture(ItemStack fish) {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation name = flat(mc, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(fish.getItem()));
        if (this.grey.containsKey(name)) return this.grey.get(name);
        Picture pic = null;
        var file = mc.getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath(name.getNamespace(), "textures/" + name.getPath() + ".png"));
        if (file.isPresent()) {
            try (var in = file.get().open(); NativeImage src = NativeImage.read(in)) {
                int n = Math.min(32, src.getWidth()), step = src.getWidth() / n; // the top square: an animated one's first frame
                int[] out = new int[n * n];
                for (int y = 0; y < n && y * step < src.getHeight(); y++) for (int x = 0; x < n; x++) {
                    int c = src.getPixel(x * step, y * step); // alpha, red, green, blue
                    int l = (int) (70 + 0.7F * (0.3F * (c >> 16 & 255) + 0.59F * (c >> 8 & 255) + 0.11F * (c & 255)));
                    out[y * n + x] = c & 0xFF000000 | l << 16 | l << 8 | l;
                }
                pic = new Picture(n, out);
            } catch (java.io.IOException e) {
                pic = null; // no picture, no soul
            }
        }
        this.grey.put(name, pic);
        return pic;
    }

    /** The item's flat picture: the first layer of its model, or the texture of the same name. */
    private static ResourceLocation flat(Minecraft mc, ResourceLocation item) {
        var file = mc.getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath(item.getNamespace(), "models/item/" + item.getPath() + ".json"));
        if (file.isPresent()) {
            try (var in = file.get().openAsReader()) {
                return ResourceLocation.parse(com.google.gson.JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("textures").get("layer0").getAsString());
            } catch (Exception e) {
                // not a flat item: by its name
            }
        }
        return ResourceLocation.fromNamespaceAndPath(item.getNamespace(), "item/" + item.getPath());
    }

    /** The screen is closing: its pictures go. */
    void close() {
        this.grey.clear();
        this.souls.clear();
    }
}
