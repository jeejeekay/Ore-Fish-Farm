package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.data.FishData;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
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
 * The soul of a fish taken out of its slot without its bucket: its item picture in grey, floating up out of the slot
 * and fading away. One per open tank or pipe screen. Works for any mod's fish, from its item's own texture.
 */
final class FishSouls {
    private static final long LIFE = 1800;
    private static final int RISE = 44;
    private static int made;

    private record Soul(ResourceLocation tex, int x, int y, long born) {}

    private final List<Soul> souls = new ArrayList<>();
    private final Map<ResourceLocation, ResourceLocation> grey = new HashMap<>();

    /** Runs a click on a fish slot; if it took the live fish out dead, its soul leaves from there (screen position). */
    void click(Slot slot, ItemStack carried, ClickType type, int x, int y, Runnable click) {
        ItemStack fish = slot.getItem().copy();
        boolean bucket = type == ClickType.PICKUP && !carried.isEmpty(); // the only way out alive
        click.run();
        if (bucket || !FishData.isLive(fish) || slot.hasItem()) return;
        ResourceLocation tex = texture(fish);
        if (tex != null) this.souls.add(new Soul(tex, x, y, Util.getMillis()));
    }

    void render(GuiGraphics g) {
        if (this.souls.isEmpty()) return;
        long now = Util.getMillis();
        this.souls.removeIf(s -> now - s.born >= LIFE);
        g.pose().pushPose();
        g.pose().translate(0, 0, 350); // over the items and the one in the hand
        for (Soul s : this.souls) {
            float t = (now - s.born) / (float) LIFE;
            float up = 1 - (1 - t) * (1 - t); // quick out of the slot, then drifting
            g.pose().pushPose();
            g.pose().translate(s.x + 8 + Mth.sin(t * 7) * 3 * t, s.y + 8 - RISE * up, 0);
            g.pose().scale(1 + 0.25F * t, 1 + 0.25F * t, 1);
            g.blit(net.minecraft.client.renderer.RenderType::guiTextured, s.tex, -8, -8, 0F, 0F, 16, 16, 16, 16, (int) (230 * (1 - t * t)) << 24 | 0xFFFFFF);
            g.pose().popPose();
        }
        g.pose().popPose();
    }

    /** The fish's item texture in light greys (made once per screen). */
    @Nullable
    private ResourceLocation texture(ItemStack fish) {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation name = picture(mc, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(fish.getItem()));
        if (this.grey.containsKey(name)) return this.grey.get(name);
        ResourceLocation id = null;
        var file = mc.getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath(name.getNamespace(), "textures/" + name.getPath() + ".png"));
        if (file.isPresent()) {
            try (var in = file.get().open(); NativeImage src = NativeImage.read(in)) {
                int w = src.getWidth(), h = Math.min(w, src.getHeight()); // an animated one: its first frame
                NativeImage out = new NativeImage(w, h, true);
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                    int c = src.getPixel(x, y); // alpha, red, green, blue
                    int l = (int) (70 + 0.7F * (0.3F * (c >> 16 & 255) + 0.59F * (c >> 8 & 255) + 0.11F * (c & 255)));
                    out.setPixel(x, y, c & 0xFF000000 | l << 16 | l << 8 | l);
                }
                id = ResourceLocation.fromNamespaceAndPath("orefishfarm", "fish_soul/" + made++);
                mc.getTextureManager().register(id, new DynamicTexture(() -> "orefishfarm fish soul", out));
            } catch (java.io.IOException e) {
                id = null; // no picture, no soul
            }
        }
        this.grey.put(name, id);
        return id;
    }

    /** The item's flat picture: the first layer of its model, or the texture of the same name. */
    private static ResourceLocation picture(Minecraft mc, ResourceLocation item) {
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
        for (ResourceLocation id : this.grey.values()) if (id != null) Minecraft.getInstance().getTextureManager().release(id);
        this.grey.clear();
        this.souls.clear();
    }
}
