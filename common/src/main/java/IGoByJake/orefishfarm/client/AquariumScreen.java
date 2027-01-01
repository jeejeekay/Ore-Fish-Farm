package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.block.TankRole;
import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.menu.AquariumMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The aquarium screen is the tank itself: the fish are in the water as plain fish items (their slots; up to four rows, a
 * scroll bar when there are more), over the sand and the wooden base with the food slots, the breeding heart, the output
 * slots and a power tank's energy bar; then the inventory. The liquid is drawn here in the habitat's colour, everything
 * else comes from the picture of the habitat's look (tools/tank_gui.py), without the rows of water a small tank lacks.
 * A newborn has a yellow asterisk until it is hovered.
 */
public class AquariumScreen extends AbstractContainerScreen<AquariumMenu> {
    private static final Identifier WATER = tex("water"), LAVA = tex("lava"), VOID = tex("void");
    private static final Identifier ICONS = Identifier.fromNamespaceAndPath(OreFishFarm.MODID, "textures/gui/tank.png");
    /** Rows of the picture: the water's first, the sand's, the wood's, the inventory's, its end. */
    private static final int WATER_Y = 20, FLOOR = 92, BASE = 103, INV = 133, END = 233;
    /** The liquid's top and bottom shades, as parts of the habitat's colour (red, green, blue). */
    private static final float[][] SHADE_WATER = {{1.17F, 0.92F, 0.83F}, {0.57F, 0.52F, 0.53F}}, SHADE_LAVA = {{0.93F, 1.13F, 1.35F}, {0.64F, 0.49F, 0.55F}},
            SHADE_VOID = {{1.38F, 2.3F, 1.37F}, {0.6F, 0.94F, 0.69F}};
    private static final int BANDS = 5, POWER_WATER = 0x36A6BD;
    private static final int SX = 172, SCROLL_Y = 42; // scroll bar
    private static final int MX = 171, MY = 20; // food meter
    private static final int EX = 175; // energy bar
    private boolean dragging;
    private BreedHeart breedButton;
    /** Newborns already reported as seen (so the server is told once). */
    private final java.util.Set<Integer> seenSent = new java.util.HashSet<>();

    private static Identifier tex(String look) {
        return Identifier.fromNamespaceAndPath(OreFishFarm.MODID, "textures/gui/tank_screen_" + look + ".png");
    }

    public AquariumScreen(AquariumMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 194, menu.invY + (END - INV));
        this.inventoryLabelY = menu.invY + 4;
        this.titleLabelY = 7;
    }

    @Override
    protected void init() {
        super.init();
        this.breedButton = addRenderableWidget(new BreedHeart(this.leftPos + 8 + AquariumMenu.BREED_COL * 18 - 1, this.topPos + this.menu.lineY - 1, b -> {
            if (this.minecraft != null && this.minecraft.gameMode != null)
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, AquariumMenu.BREEDING_BUTTON);
        }));
        updateBreedButton();
    }

    /** No free fish slot: a baby would have nowhere to go. */
    private boolean breedingFull() {
        return this.menu.get(TankBlockEntity.D_FISH) >= this.menu.blocks * TankBlockEntity.FISH;
    }

    private boolean breedingOn() {
        return this.menu.get(TankBlockEntity.D_BREEDING) == 1;
    }

    private Component breedLabel() {
        if (breedingFull()) return Component.translatable("gui.orefishfarm.breeding_full");
        return Component.translatable(breedingOn() ? "gui.orefishfarm.breeding_on" : "gui.orefishfarm.breeding_off");
    }

    /** Shown only on aquariums big enough to breed in; greyed out when there's no room for a baby. */
    private void updateBreedButton() {
        if (this.breedButton == null) return;
        this.breedButton.visible = this.menu.blocks >= TankBlockEntity.BREED_MIN_BLOCKS;
        this.breedButton.active = !breedingFull();
        this.breedButton.pink = breedingOn() && !breedingFull();
        Component label = breedLabel();
        if (!label.equals(this.breedButton.getMessage())) {
            this.breedButton.setMessage(label);
            this.breedButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(label));
        }
    }

    /** The breeding switch: a slot-sized button with a heart, pink when on, faded grey when off or full. */
    private static final class BreedHeart extends net.minecraft.client.gui.components.Button {
        private static final String[] HEART = {
                ".XX...XX.",
                "XXXX.XXXX",
                "XXXXXXXXX",
                "XXXXXXXXX",
                ".XXXXXXX.",
                "..XXXXX..",
                "...XXX...",
                "....X...."};
        boolean pink;

        BreedHeart(int x, int y, OnPress press) {
            super(x, y, 18, 18, Component.empty(), press, DEFAULT_NARRATION);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
            int x = getX(), y = getY();
            boolean hot = this.active && isHoveredOrFocused();
            pic(g, WATER, x, y, 200, hot ? 40 : 20, 18, 18);
            int fill = this.pink ? (hot ? 0xFFFF8CC0 : 0xFFF06292) : 0xFF6B5138;
            int edge = this.pink ? 0xFF8E1F4E : 0xFF3D2614;
            int hx = x + 5, hy = y + 5;
            for (int r = 0; r < HEART.length; r++) {
                for (int c = 0; c < HEART[r].length(); c++) {
                    if (HEART[r].charAt(c) != 'X') continue;
                    boolean rim = !on(r - 1, c) || !on(r + 1, c) || !on(r, c - 1) || !on(r, c + 1);
                    g.fill(hx + c, hy + r, hx + c + 1, hy + r + 1, rim ? edge : fill);
                }
            }
            if (this.pink) g.fill(hx + 2, hy + 1, hx + 3, hy + 2, 0xFFFFD0E4); // shine
        }

        private static boolean on(int r, int c) {
            return r >= 0 && r < HEART.length && c >= 0 && c < HEART[r].length() && HEART[r].charAt(c) == 'X';
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateBreedButton();
    }

    /** Height of the fish rows on show, and of the scroll bar beside them (only with four rows). */
    private int waterH() { return this.menu.visRows * 18; }

    private int sh() { return waterH() - (SCROLL_Y - WATER_Y); }

    private boolean power() {
        return this.menu.controller.role() == TankRole.POWER;
    }

    private final FishSouls souls = new FishSouls();

    @Override
    protected void slotClicked(net.minecraft.world.inventory.Slot slot, int id, int button, net.minecraft.world.inventory.ContainerInput type) {
        if (slot instanceof AquariumMenu.FishSlot) this.souls.click(slot, this.menu.getCarried().copy(), type, this.leftPos + slot.x, this.topPos + slot.y, () -> super.slotClicked(slot, id, button, type));
        else super.slotClicked(slot, id, button, type);
    }

    @Override
    public void removed() {
        super.removed();
        this.souls.close();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        super.extractRenderState(g, mx, my, partial);
        this.souls.render(g);
        int x = mx - this.leftPos, y = my - this.topPos;
        List<Component> tips = new ArrayList<>();
        if (in(x, y, MX, MY, 16, 16)) tips.add(Component.translatable("gui.orefishfarm.food_left", this.menu.get(TankBlockEntity.D_FOOD) / 10));
        if (power() && in(x, y, EX, this.menu.lineY - 1, 8, 18)) {
            tips.add(Component.translatable("gui.orefishfarm.energy", this.menu.get(TankBlockEntity.D_ENERGY) / 10));
            tips.add(Component.translatable("gui.orefishfarm.power_rate", this.menu.get(TankBlockEntity.D_RATE)).withStyle(ChatFormatting.GOLD));
        }
        else if (tips.isEmpty() && in(x, y, 0, 0, this.imageWidth, this.menu.lineY - 8)) {
            tips.add(Component.translatable("gui.orefishfarm.aquarium_info", this.menu.get(TankBlockEntity.D_FISH), this.menu.get(TankBlockEntity.D_BLOCKS)));
            tips.add(Component.translatable("gui.orefishfarm.habitat", FishData.habitatName(this.menu.controller.habitat())).withStyle(ChatFormatting.AQUA));
            if (this.menu.get(TankBlockEntity.D_PROTECTED) == 1) tips.add(Component.translatable("gui.orefishfarm.protected").withStyle(ChatFormatting.GREEN));
        }
        // Hovering a newborn marks it seen (tells the server once).
        if (this.hoveredSlot instanceof AquariumMenu.FishSlot seen && seen.hasItem() && IGoByJake.orefishfarm.data.FishGenes.isUnseen(seen.getItem())
                && this.seenSent.add(seen.index()) && this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, AquariumMenu.SEEN_BUTTON + seen.index());
        }
        if (!tips.isEmpty() && this.menu.getCarried().isEmpty() && (this.hoveredSlot == null || this.hoveredSlot instanceof AquariumMenu.FishSlot && !this.hoveredSlot.hasItem())) g.setComponentTooltipForNextFrame(this.font, tips, mx, my);
    }

    /**
     * A fish out of its habitat: the warning goes on the end of its tooltip's habitat line ("Habitat: Water ⚠ wrong
     * tank" in red, or "kept alive by habitat food" in green), so the normal tooltip (with its stat bars) stays the
     * only one.
     */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (!(this.hoveredSlot instanceof AquariumMenu.FishSlot fs) || !fs.hasItem() || fs.getItem() != stack
                || !this.menu.controller.isForeign(stack)) return lines;
        boolean kept = this.menu.get(TankBlockEntity.D_PROTECTED) == 1;
        Component note = kept ? Component.translatable("gui.orefishfarm.kept_alive_short").withStyle(ChatFormatting.GREEN)
                : Component.translatable("gui.orefishfarm.wrong_habitat_short").withStyle(ChatFormatting.RED);
        List<Component> out = new ArrayList<>(lines);
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                    && t.getKey().equals(IGoByJake.orefishfarm.TooltipEvents.HABITAT_KEY)) {
                out.set(i, out.get(i).copy().append(" ").append(note));
                return out;
            }
        }
        out.add(IGoByJake.orefishfarm.TooltipEvents.habitatLine(FishData.habitatOf(stack)).append(" ").append(note));
        return out;
    }

    private static boolean in(int x, int y, int rx, int ry, int w, int h) {
        return x >= rx && y >= ry && x < rx + w && y < ry + h;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        super.extractBackground(g, mx, my, partial);
        int l = this.leftPos, t = this.topPos, wh = waterH();
        FishData.Habitat h = FishData.habitat(this.menu.controller.habitat());
        boolean lava = h.look().equals("lava"), voids = h.look().equals("void");
        Identifier tex = lava ? LAVA : voids ? VOID : WATER;
        // The liquid, darker toward the bottom in steps.
        float[][] shade = lava ? SHADE_LAVA : voids ? SHADE_VOID : SHADE_WATER;
        int c = power() && !lava && !voids ? POWER_WATER : h.color();
        int top = t + WATER_Y - 2, deep = wh + 6; // to a little below the sand's edge
        for (int k = 0; k < BANDS; k++)
            g.fill(l + 1, top + deep * k / BANDS, l + this.imageWidth - 1, top + deep * (k + 1) / BANDS, shade(c, shade, k / (BANDS - 1F)));
        float time = (Util.getMillis() % 1_000_000L) / 1000F;
        g.enableScissor(l + 3, t + WATER_Y - 2, l + this.imageWidth - 3, t + WATER_Y + wh);
        for (int k = 0; k < 5; k++) {
            int bx = l + 20 + k * 37 + (int) (Mth.sin(time * 1.7F + k * 1.9F) * 1.5F);
            int by = t + WATER_Y + wh - (int) ((time * 9 + k * 23) % (wh + 8));
            pic(g, ICONS, bx, by, k % 2 == 0 ? 204 : 210, 18, k % 2 == 0 ? 4 : 6, k % 2 == 0 ? 4 : 6);
        }
        g.disableScissor();
        // The tank: lid to the last row of water on show, then the sand, the wood and the inventory.
        pic(g, tex, l, t, 0, 0, this.imageWidth, WATER_Y + wh);
        pic(g, tex, l, t + WATER_Y + wh, 0, FLOOR, this.imageWidth, END - FLOOR);
        for (Slot sl : this.menu.slots) {
            if (sl.index >= this.menu.sharedStart && sl.index < this.menu.playerStart) pic(g, tex, l + sl.x - 1, t + sl.y - 1, 200, 0, 18, 18);
        }

        // Food meter: the jar of fish food, full from the bottom up.
        pic(g, tex, l + MX, t + MY, 200, 80, 16, 16);
        int left = Mth.ceil(this.menu.get(TankBlockEntity.D_FOOD) / 1000F * 16);
        if (left > 0) pic(g, tex, l + MX, t + MY + 16 - left, 200, 60 + 16 - left, 16, left);

        // Energy bar (power tanks), in the wood.
        if (power()) {
            int ey = t + this.menu.lineY - 1;
            pic(g, tex, l + EX, ey, 220, 20, 8, 18);
            int en = Mth.ceil(this.menu.get(TankBlockEntity.D_ENERGY) / 1000F * 16);
            if (en > 0) pic(g, tex, l + EX, ey + 17 - en, 220, 40 + 17 - en, 8, en);
        }

        // Scroll bar, only when there are more fish rows than fit.
        int max = this.menu.maxRow();
        if (max > 0) {
            int sy = t + SCROLL_Y;
            pic(g, tex, l + SX, sy, 232, 0, 14, sh() - 1);
            pic(g, tex, l + SX, sy + sh() - 1, 232, 71, 14, 1);
            pic(g, tex, l + SX + 2, sy + 2 + (int) ((sh() - 19) * (this.menu.row() / (float) max)), 220, 0, 10, 15);
        }

        // Carrying a live fish: the free slots it could go in light up.
        if (FishData.isFish(this.menu.getCarried())) {
            for (Slot s : this.menu.slots) {
                if (s instanceof AquariumMenu.FishSlot fs && fs.isActive() && !fs.hasItem()) {
                    g.fill(l + s.x, t + s.y, l + s.x + 16, t + s.y + 16, 0x5080FF80);
                }
            }
        }
        // Slot extras: fish out of their habitat, empty food hints.
        boolean safe = this.menu.get(TankBlockEntity.D_PROTECTED) == 1;
        for (Slot s : this.menu.slots) {
            int sx = l + s.x, sy = t + s.y;
            if (s instanceof AquariumMenu.FishSlot fs) {
                if (!fs.isActive()) continue;
                if (fs.hasItem() && this.menu.controller.isForeign(fs.getItem())) {
                    boolean flash = !safe && (Util.getMillis() / 300) % 2 == 0;
                    g.fill(sx, sy, sx + 16, sy + 16, safe ? 0x5040A0FF : flash ? 0x90FF2020 : 0x60FF2020);
                }
            } else if (s.index >= this.menu.sharedStart && s.index < this.menu.foodEnd() && !s.hasItem()) {
                pic(g, tex, sx, sy, 200, 80, 16, 16); // an empty food slot: a faded jar
            }
        }
    }

    /** Part of a 256x256 picture. */
    private static void pic(GuiGraphicsExtractor g, Identifier tex, int x, int y, int u, int v, int w, int h) {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, x, y, (float) u, (float) v, w, h, 256, 256);
    }

    /** A step between the liquid's top (0) and bottom (1) shade. */
    private static int shade(int rgb, float[][] parts, float down) {
        int out = 0xFF;
        for (int k = 0; k < 3; k++) out = out << 8 | Mth.clamp((int) ((rgb >> (16 - 8 * k) & 255) * Mth.lerp(down, parts[0][k], parts[1][k])), 0, 255);
        return out;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        // Newborns not yet looked at: a yellow asterisk in the slot's corner.
        for (Slot s : this.menu.slots) {
            if (s instanceof AquariumMenu.FishSlot fs && fs.hasItem() && IGoByJake.orefishfarm.data.FishGenes.isUnseen(fs.getItem()) && !this.seenSent.contains(fs.index())) {
                g.text(this.font, "*", s.x + 11, s.y - 1, 0xFFFFFF55, true);
            }
        }
        g.text(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFF1D3540, false);
        g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
        Component s = statusText();
        if (s != null) {
            int w = this.font.width(s);
            int x = (this.imageWidth - w) / 2, y = WATER_Y + waterH();
            g.fill(x - 4, y, x + w + 4, y + 11, 0xB0101820);
            g.text(this.font, s, x, y + 2, 0xFFFFFFFF, false);
        }
    }

    private Component statusText() {
        return switch (this.menu.get(TankBlockEntity.D_STATUS)) {
            case TankBlockEntity.NO_FISH -> Component.translatable(power() ? "gui.orefishfarm.status.no_power_fish" : "gui.orefishfarm.status.no_fish");
            case TankBlockEntity.NO_POWER_FISH -> Component.translatable("gui.orefishfarm.status.no_power_fish");
            case TankBlockEntity.NO_FOOD -> Component.translatable("gui.orefishfarm.status.no_food");
            case TankBlockEntity.OUTPUT_FULL -> Component.translatable("gui.orefishfarm.status.output_full");
            case TankBlockEntity.ENERGY_FULL -> Component.translatable("gui.orefishfarm.status.energy_full");
            case TankBlockEntity.NEEDS_HABITAT_FOOD -> Component.translatable("gui.orefishfarm.status.needs_habitat_food",
                    this.menu.get(TankBlockEntity.D_DIES_IN)).withStyle(ChatFormatting.YELLOW);
            case TankBlockEntity.DYING -> Component.translatable("gui.orefishfarm.status.dying", this.menu.get(TankBlockEntity.D_DIES_IN)).withStyle(ChatFormatting.RED);
            default -> null;
        };
    }

    // ---- scrolling

    private void scrollTo(int row) {
        int r = Mth.clamp(row, 0, this.menu.maxRow());
        if (r == this.menu.row()) return;
        this.menu.setRow(r);
        if (this.minecraft != null && this.minecraft.gameMode != null) this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, r);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double delta) {
        if (this.menu.maxRow() > 0) {
            scrollTo(this.menu.row() - (int) Math.signum(delta));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, delta);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent click, boolean twice) {
        double mx = click.x(), my = click.y();
        int button = click.button();
        if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && in((int) mx - this.leftPos, (int) my - this.topPos, SX, SCROLL_Y, 14, sh()) && this.menu.maxRow() > 0) {
            this.dragging = true;
            dragTo(my);
            return true;
        }
        return super.mouseClicked(click, twice);
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent click, double dx, double dy) {
        double my = click.y();
        if (this.dragging) {
            dragTo(my);
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent click) {
        this.dragging = false;
        return super.mouseReleased(click);
    }

    private void dragTo(double my) {
        float f = (float) ((my - this.topPos - SCROLL_Y - 9.5) / (sh() - 19));
        scrollTo(Math.round(Mth.clamp(f, 0F, 1F) * this.menu.maxRow()));
    }
}
