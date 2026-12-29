package IGoByJake.orefishfarm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Where this mod's fish and items are drawn to: Minecraft collects what to draw and draws it at the end. */
public record Brush(SubmitNodeCollector out, CameraRenderState camera) {
    public void item(ItemStack stack, ItemDisplayContext ctx, int light, PoseStack pose, @Nullable Level level) {
        item(stack, ctx, light, pose, this.out, level);
    }

    static void item(ItemStack stack, ItemDisplayContext ctx, int light, PoseStack pose, SubmitNodeCollector out, @Nullable Level level) {
        ItemStackRenderState look = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(look, stack, ctx, level, null, 0);
        look.submit(pose, out, light, OverlayTexture.NO_OVERLAY, 0);
    }
}
