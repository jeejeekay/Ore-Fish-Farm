package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.data.FishData;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The soul of a fish taken out of its slot without its bucket: its item picture in grey, floating up out of the slot
 * and fading away. One per open tank or pipe screen. Works for any mod's fish, from its item's own texture.
 */
final class FishSouls {
    private static final long LIFE = 1800;
    private static final int RISE = 44;

    private record Soul(Picture pic, int x, int y, long born) {}

    private final List<Soul> souls = new ArrayList<>();
    /** A picture's own pixels, drawn one by one: 26.4 has no simple texture made in code any more, and this is a handful of squares. */
    private record Picture(int size, int[] pixels) {}

    private final Map<Identifier, Picture> grey = new HashMap<>();

    /** Runs a click on a fish slot; if it took the live fish out dead, its soul leaves from there (screen position). */
    void click(Slot slot, ItemStack carried, ContainerInput type, int x, int y, Runnable click) {
        ItemStack fish = slot.getItem().copy();
        boolean bucket = type == ContainerInput.PICKUP && !carried.isEmpty(); // the only way out alive
        click.run();
        if (bucket || !FishData.isLive(fish) || slot.hasItem()) return;
        Picture pic = texture(fish);
        if (pic != null) this.souls.add(new Soul(pic, x, y, Util.getMillis()));
    }

    void render(GuiGraphicsExtractor g) {
        if (this.souls.isEmpty()) return;
        long now = Util.getMillis();
        this.souls.removeIf(s -> now - s.born >= LIFE);
        g.nextStratum(); // over the items and the one in the hand
        for (Soul s : this.souls) {
            float t = (now - s.born) / (float) LIFE;
            float up = 1 - (1 - t) * (1 - t); // quick out of the slot, then drifting
            g.pose().pushMatrix();
            g.pose().translate(s.x + 8 + Mth.sin(t * 7) * 3 * t, s.y + 8 - RISE * up);
            g.pose().scale(1 + 0.25F * t, 1 + 0.25F * t);
            int alpha = (int) (230 * (1 - t * t)), n = s.pic.size;
            g.pose().scale(16F / n, 16F / n);
            for (int i = 0; i < n * n; i++) {
                int c = s.pic.pixels[i], a = (c >>> 24) * alpha / 255, px = i % n - n / 2, py = i / n - n / 2;
                if (a > 0) g.fill(px, py, px + 1, py + 1, a << 24 | c & 0xFFFFFF);
            }
            g.pose().popMatrix();
        }
    }

    /** The fish's item texture in light greys (made once per screen). */
    @Nullable
    private Picture texture(ItemStack fish) {
        Minecraft mc = Minecraft.getInstance();
        Identifier name = picture(mc, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(fish.getItem()));
        if (this.grey.containsKey(name)) return this.grey.get(name);
        Picture pic = null;
        var file = mc.getResourceManager().getResource(Identifier.fromNamespaceAndPath(name.getNamespace(), "textures/" + name.getPath() + ".png"));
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
    private static Identifier picture(Minecraft mc, Identifier item) {
        var file = mc.getResourceManager().getResource(Identifier.fromNamespaceAndPath(item.getNamespace(), "models/item/" + item.getPath() + ".json"));
        if (file.isPresent()) {
            try (var in = file.get().openAsReader()) {
                return Identifier.parse(com.google.gson.JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("textures").get("layer0").getAsString());
            } catch (Exception e) {
                // not a flat item: by its name
            }
        }
        return Identifier.fromNamespaceAndPath(item.getNamespace(), "item/" + item.getPath());
    }

    /** The screen is closing: its pictures go. */
    void close() {
        this.grey.clear();
        this.souls.clear();
    }
}
