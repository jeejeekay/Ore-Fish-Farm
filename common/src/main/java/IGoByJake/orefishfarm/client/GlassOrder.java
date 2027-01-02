package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.Registry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps the glass and water of pipes and tanks in the right order while you move about close to them.
 *
 * <p>Since 26.1 both are on one see-through layer, farthest first, and Minecraft sorts it again only when you step into
 * another block. A pipe has joints in the middle of its block. Once you are past one, the piece that was the farther one
 * is the nearer one, and until the next sort a slit of its water is missing. So the few sections with pipes or tanks
 * right around you are sorted again at those joints too. Standing still costs nothing. With Sodium there is nothing to
 * sort here (it keeps its own order), and the lists are empty.
 */
public final class GlassOrder {
    /** Where in a block two neighbouring pieces of a pipe are equally far: halfway between their middles. */
    private static final double FIRST = 5.25 / 16, SECOND = 10.75 / 16;
    /** Beyond this many blocks the slit is thinner than a pixel. */
    private static final double NEAR = 8;

    private static final List<SectionRenderDispatcher.RenderSection> WAITING = new ArrayList<>();
    private static int lastX, lastY, lastZ;

    private GlassOrder() {}

    /** Every frame, before the world is drawn. */
    public static void frame(Vec3 cam) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            WAITING.clear();
            return;
        }
        int x = part(cam.x), y = part(cam.y), z = part(cam.z);
        if (x != lastX || y != lastY || z != lastZ) {
            lastX = x;
            lastY = y;
            lastZ = z;
            WAITING.clear();
            if (mc.gameRenderer.useImprovedTransparency()) return; // drawn without any order
            for (var s : mc.levelRenderer.nearbyVisibleSections()) if (near(s.getRenderOrigin(), cam) && ours(mc, s.getRenderOrigin())) WAITING.add(s);
        }
        // One that is being sorted already began from where you were: it goes again after that.
        if (!WAITING.isEmpty()) WAITING.removeIf(s -> {
            if (!s.hasTranslucentGeometry()) return true;
            if (s.transparencyResortingScheduled()) return false;
            s.resortTransparency();
            return true;
        });
    }

    /** Which stretch between two joints this is, counted through all blocks. */
    private static int part(double at) {
        int block = Mth.floor(at);
        double in = at - block;
        return block * 3 + (in < FIRST ? 0 : in < SECOND ? 1 : 2);
    }

    private static boolean near(BlockPos o, Vec3 cam) {
        double x = off(cam.x, o.getX()), y = off(cam.y, o.getY()), z = off(cam.z, o.getZ());
        return x * x + y * y + z * z < NEAR * NEAR;
    }

    /** How far outside the section, which starts at {@code from}. */
    private static double off(double at, double from) {
        return at < from ? from - at : Math.max(0, at - from - 16);
    }

    /** Whether the section can hold a pipe or a tank (a look at the list of blocks it uses, not at every block). */
    private static boolean ours(Minecraft mc, BlockPos o) {
        var chunk = mc.level.getChunk(SectionPos.blockToSectionCoord(o.getX()), SectionPos.blockToSectionCoord(o.getZ()));
        int i = mc.level.getSectionIndex(o.getY());
        return i >= 0 && i < chunk.getSections().length && chunk.getSection(i).maybeHas(b -> b.is(Registry.PIPE_TANK.get()) || b.is(Registry.FISH_TANK.get()));
    }
}
