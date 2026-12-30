package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.block.TankBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The outline on a looked-at tank. Vanilla draws block outlines before the translucent layer, so a tank's own
 * glass and water drew over it and it looked faded. Here vanilla's is skipped for tanks and the same outline
 * (black, 40% like vanilla's) is drawn after the translucent blocks, a hair outside the block so the glass faces
 * can't cover it.
 */
public final class TankOutline {
    private TankOutline() {}

    /** Whether vanilla's outline of this block is skipped (each loader asks before drawing it). */
    public static boolean skipVanilla(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.getBlockState(pos).getBlock() instanceof TankBlock;
    }

    /** When Minecraft collects what to draw: asks for the outline after the translucent blocks. */
    public static void render(PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector out, Vec3 cam) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.gui.hud.isHidden() || mc.getCameraEntity() == null) return;
        HitResult hit = mc.hitResult;
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = bh.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        if (!(state.getBlock() instanceof TankBlock) || !mc.level.getWorldBorder().isWithinBounds(pos)) return;
        VoxelShape shape = state.getShape(mc.level, pos, CollisionContext.of(mc.getCameraEntity()));
        if (shape.isEmpty()) return;

        pose.pushPose();
        pose.translate(pos.getX() - cam.x + 0.5, pos.getY() - cam.y + 0.5, pos.getZ() - cam.z + 0.5);
        pose.scale(1.004F, 1.004F, 1.004F);
        pose.translate(-0.5, -0.5, -0.5);
        out.submitShapeOutline(pose, shape, RenderTypes.linesTranslucent(), 0x66000000, mc.getWindow().getAppropriateLineWidth(), true);
        pose.popPose();
    }
}
