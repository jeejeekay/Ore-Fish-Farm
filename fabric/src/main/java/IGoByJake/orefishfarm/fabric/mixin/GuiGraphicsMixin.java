package IGoByJake.orefishfarm.fabric.mixin;

import IGoByJake.orefishfarm.client.StatBarsTooltip;
import IGoByJake.orefishfarm.client.TackleBubble;
import IGoByJake.orefishfarm.data.StatBars;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Tooltips on Fabric: a fish's stat line drawn as bars (Forge: GatherComponents), and none over the tackle bubble (Forge: RenderTooltipEvent.Pre). */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsMixin {
    @Inject(method = "tooltip", at = @At("HEAD"), cancellable = true)
    private void orefishfarm$tackleBubble(Font font, List<ClientTooltipComponent> lines, int x, int y, ClientTooltipPositioner positioner, @Nullable Identifier style, int linesBeforeSpace, CallbackInfo ci) {
        if (TackleBubble.hideTooltip(x, y)) ci.cancel();
    }

    /** Vanilla's lines, with the stat line swapped for the bars. */
    @Inject(method = "createTooltipComponents", at = @At("RETURN"), cancellable = true)
    private static void orefishfarm$statBars(List<Component> lines, Optional<TooltipComponent> image, CallbackInfoReturnable<List<ClientTooltipComponent>> cir) {
        for (int i = 0; i < lines.size(); i++) {
            StatBars bars = StatBars.fromMarker(lines.get(i));
            if (bars == null) continue;
            List<ClientTooltipComponent> list = new ArrayList<>(cir.getReturnValue());
            list.set(image.isPresent() && i >= 1 ? i + 1 : i, new StatBarsTooltip(bars)); // (a picture goes in after the first line)
            cir.setReturnValue(list);
            return;
        }
    }
}
