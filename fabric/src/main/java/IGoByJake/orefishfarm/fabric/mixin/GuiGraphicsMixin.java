package IGoByJake.orefishfarm.fabric.mixin;

import IGoByJake.orefishfarm.client.StatBarsTooltip;
import IGoByJake.orefishfarm.client.TackleBubble;
import IGoByJake.orefishfarm.data.StatBars;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Tooltips on Fabric: a fish's stat line drawn as bars (Forge: GatherComponents), and none over the tackle bubble (Forge: RenderTooltipEvent.Pre). */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsMixin {
    @Shadow
    private void setTooltipForNextFrameInternal(Font font, List<ClientTooltipComponent> lines, int x, int y, ClientTooltipPositioner positioner, @org.jetbrains.annotations.Nullable net.minecraft.resources.Identifier style, boolean replace, boolean roomAfterFirst) {
        throw new AssertionError();
    }

    @Inject(method = "tooltip", at = @At("HEAD"), cancellable = true)
    private void orefishfarm$tackleBubble(Font font, List<ClientTooltipComponent> lines, int x, int y, ClientTooltipPositioner positioner, @org.jetbrains.annotations.Nullable net.minecraft.resources.Identifier style, boolean roomAfterFirst, CallbackInfo ci) {
        if (TackleBubble.hideTooltip(x, y)) ci.cancel();
    }

    /** The same as vanilla's item tooltip, with the stat line swapped for the bars. */
    @Inject(method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;IILnet/minecraft/resources/Identifier;Z)V", at = @At("HEAD"), cancellable = true)
    private void orefishfarm$statBars(Font font, List<Component> lines, Optional<TooltipComponent> image, int x, int y, @org.jetbrains.annotations.Nullable net.minecraft.resources.Identifier style, boolean roomAfterFirst, CallbackInfo ci) {
        int at = -1;
        StatBars bars = null;
        for (int i = 0; i < lines.size() && bars == null; i++) {
            bars = StatBars.fromMarker(lines.get(i));
            if (bars != null) at = i;
        }
        if (bars == null) return;
        List<ClientTooltipComponent> list = new ArrayList<>();
        for (Component line : lines) list.add(ClientTooltipComponent.create(line.getVisualOrderText()));
        image.ifPresent(c -> list.add(1, ClientTooltipComponent.create(c)));
        list.set(image.isPresent() && at >= 1 ? at + 1 : at, new StatBarsTooltip(bars));
        this.setTooltipForNextFrameInternal(font, list, x, y, DefaultTooltipPositioner.INSTANCE, style, false, roomAfterFirst);
        ci.cancel();
    }
}
