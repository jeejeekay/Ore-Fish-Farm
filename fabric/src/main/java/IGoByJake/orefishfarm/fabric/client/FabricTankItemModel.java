package IGoByJake.orefishfarm.fabric.client;

import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

/**
 * The Fish Tank (and Pipe Tank) in an inventory, drawn like Forge's two-part item model: the frame, sand and plants cut out, the glass
 * and water translucent (drawn after, over them). One translucent layer for all of it drew parts in the wrong order.
 */
public class FabricTankItemModel extends ForwardingBakedModel {
    /** The water and any of the tank's glass textures (tank_glass_<edges>). */
    private static boolean seeThrough(ResourceLocation sprite) {
        return sprite.getPath().startsWith("block/tank_glass") || sprite.getPath().equals("block/water_still");
    }

    /** Every quad translucent (the Pipe Tank item, like its Forge model's render_type). */
    private final boolean allTranslucent;

    public FabricTankItemModel(BakedModel base, boolean allTranslucent) {
        this.wrapped = base;
        this.allTranslucent = allTranslucent;
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitItemQuads(ItemStack stack, Supplier<RandomSource> random, RenderContext context) {
        Renderer r = RendererAccess.INSTANCE.getRenderer();
        if (r == null) {
            super.emitItemQuads(stack, random, context);
            return;
        }
        RenderMaterial translucent = r.materialFinder().blendMode(0, BlendMode.TRANSLUCENT).find();
        RenderMaterial cutout = this.allTranslucent ? translucent : r.materialFinder().blendMode(0, BlendMode.CUTOUT).find();
        QuadEmitter out = context.getEmitter();
        for (Direction d : Direction.values()) for (BakedQuad q : this.wrapped.getQuads(null, d, random.get())) emit(out, q, cutout, translucent);
        for (BakedQuad q : this.wrapped.getQuads(null, null, random.get())) emit(out, q, cutout, translucent);
    }

    private static void emit(QuadEmitter out, BakedQuad q, RenderMaterial cutout, RenderMaterial translucent) {
        out.fromVanilla(q, seeThrough(q.getSprite().contents().name()) ? translucent : cutout, null).emit();
    }
}
