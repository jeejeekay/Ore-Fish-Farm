package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.pipe.PipeMenu;
import IGoByJake.orefishfarm.pipe.PipeNet;
import IGoByJake.orefishfarm.pipe.PipePackets;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

/**
 * The pipe network screen, like looking into a pipe: water with dark sides (drawn by tools/pipe_gui.py). Left: the inventories the network touches, lettered (click one to rename it). Right: the
 * commands, top one first: item (click with an item to set it, with an empty hand to clear it = any item), From and
 * To (click for the next inventory, right-click for the previous one), Keep (click to type an amount; empty = move
 * everything), On/Off, move up/down, delete. Below: the fish slots and the player's inventory.
 */
public class PipeScreen extends AbstractContainerScreen<PipeMenu> {
    private static final int LIST_X = 6, LIST_Y = 18, LIST_W = 114, ROW_H = 18, LIST_ROWS = 5;
    private static final int CMD_X = 126, CMD_Y = 18, CMD_W = 198, CMD_ROW = 20, CMD_ROWS = 5;
    private static final net.minecraft.resources.Identifier PICTURE = IGoByJake.orefishfarm.OreFishFarm.id("textures/gui/pipe_screen.png");
    private static final int TEXT = 0xFFEAF6FB, DIM = 0xFFA9C6D4, BUTTON = 0xFF2B5870, ROW_A = 0xFF0B1C28, ROW_B = 0xFF0E2330, ROW_HOVER = 0xFF1A3C50;
    private static final int EDIT_NONE = 0, EDIT_NAME = 1, EDIT_KEEP = 2;

    private int listScroll, cmdScroll;
    private EditBox edit;
    private int editKind = EDIT_NONE, editTarget;

    public PipeScreen(PipeMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, PipeMenu.W, PipeMenu.H);
        this.titleLabelX = LIST_X;
        this.titleLabelY = 6;
        this.inventoryLabelX = PipeMenu.INV_X;
        this.inventoryLabelY = PipeMenu.INV_Y - 10;
    }

    @Override
    protected void init() {
        super.init();
        this.edit = new EditBox(this.font, 0, 0, 80, 12, Component.empty());
        this.edit.setBordered(true);
        this.edit.setVisible(false);
        this.edit.setMaxLength(24);
    }

    // ================================================================== drawing

    private final FishSouls souls = new FishSouls();

    @Override
    protected void slotClicked(net.minecraft.world.inventory.Slot slot, int id, int button, net.minecraft.world.inventory.ContainerInput type) {
        if (slot != null && slot.index < PipeNet.MAX_FISH) this.souls.click(slot, this.menu.getCarried().copy(), type, this.leftPos + slot.x, this.topPos + slot.y, () -> super.slotClicked(slot, id, button, type));
        else super.slotClicked(slot, id, button, type);
    }

    @Override
    public void removed() {
        super.removed();
        this.souls.close();
    }

    @Override
    public void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
        super.extractContents(g, mx, my, partial);
        if (this.edit.isVisible()) this.edit.extractRenderState(g, mx, my, partial);
        this.souls.render(g);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        super.extractBackground(g, mx, my, partial);
        int x = this.leftPos, y = this.topPos;
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, PICTURE, x, y, 0F, 0F, this.imageWidth, this.imageHeight, 512, 256);
        box(g, x + LIST_X - 1, y + LIST_Y - 1, LIST_W + 2, LIST_ROWS * ROW_H + 2, ROW_A);
        box(g, x + CMD_X - 1, y + CMD_Y - 1, CMD_W + 2, CMD_ROWS * CMD_ROW + 2, ROW_A);
        // Fish slots: as many as the network has; the rest shown as hatched water.
        for (int i = 0; i < PipeNet.MAX_FISH; i++) {
            int sx = x + PipeMenu.FISH_X - 1 + (i % PipeMenu.FISH_COLS) * 18, sy = y + PipeMenu.FISH_Y - 1 + (i / PipeMenu.FISH_COLS) * 18;
            if (i < this.menu.capacity) slot(g, sx, sy);
            else g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, PICTURE, sx, sy, 332F, 0F, 18, 18, 512, 256);
        }
        drawList(g, mx, my);
        drawCommands(g, mx, my);
    }

    private void drawList(GuiGraphicsExtractor g, int mx, int my) {
        List<PipeMenu.EndpointView> eps = this.menu.endpoints;
        this.listScroll = Mth.clamp(this.listScroll, 0, Math.max(0, eps.size() - LIST_ROWS));
        int x = this.leftPos + LIST_X, y0 = this.topPos + LIST_Y;
        if (eps.isEmpty()) {
            g.textWithWordWrap(this.font, Component.translatable("screen.orefishfarm.pipe.no_inventories"), x + 4, y0 + 4, LIST_W - 8, DIM);
            return;
        }
        for (int r = 0; r < LIST_ROWS; r++) {
            int i = r + this.listScroll;
            if (i >= eps.size()) break;
            PipeMenu.EndpointView e = eps.get(i);
            int y = y0 + r * ROW_H;
            boolean hover = in(mx, my, x, y, LIST_W, ROW_H);
            g.fill(x, y, x + LIST_W, y + ROW_H, hover ? ROW_HOVER : r % 2 == 0 ? ROW_A : ROW_B);
            badge(g, x + 2, y + 2, e.letter());
            Block block = e.block() == null ? null : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(e.block());
            if (block != null) g.item(new ItemStack(block), x + 18, y + 1);
            String name = e.name().isEmpty() ? (block == null ? "?" : block.getName().getString()) : e.name();
            int color = e.missing() ? 0xFFFF6060 : e.name().isEmpty() ? DIM : 0xFFFFFFFF;
            if (!(this.editKind == EDIT_NAME && this.editTarget == e.id()))
                g.text(this.font, this.font.plainSubstrByWidth(name, LIST_W - 40), x + 36, y + 5, color, true);
        }
        scrollbar(g, x + LIST_W - 3, y0, LIST_ROWS * ROW_H, this.listScroll, eps.size(), LIST_ROWS);
    }

    /** The first fish (its bucket) working on command i, or empty. */
    private ItemStack workerOn(int i) {
        for (int k = 0; k < PipeNet.MAX_FISH; k++) {
            PipeMenu.FishView f = this.menu.fish[k];
            if (f != null && f.command() == i && k < this.menu.slots.size()) return this.menu.slots.get(k).getItem();
        }
        return ItemStack.EMPTY;
    }

    private void drawCommands(GuiGraphicsExtractor g, int mx, int my) {
        int x = this.leftPos + CMD_X, y0 = this.topPos + CMD_Y;
        g.text(this.font, Component.translatable("screen.orefishfarm.pipe.commands"), x, this.topPos + 6, TEXT, true);
        button(g, x + CMD_W - 14, this.topPos + 4, 14, 11, "+", in(mx, my, x + CMD_W - 14, this.topPos + 4, 14, 11), 0xFF3F8F4A);
        List<PipeMenu.CommandView> cmds = this.menu.commands;
        this.cmdScroll = Mth.clamp(this.cmdScroll, 0, Math.max(0, cmds.size() - CMD_ROWS));
        if (cmds.isEmpty()) {
            g.textWithWordWrap(this.font, Component.translatable("screen.orefishfarm.pipe.no_commands"), x + 4, y0 + 4, CMD_W - 8, DIM);
            return;
        }
        for (int r = 0; r < CMD_ROWS; r++) {
            int i = r + this.cmdScroll;
            if (i >= cmds.size()) break;
            PipeMenu.CommandView c = cmds.get(i);
            int y = y0 + r * CMD_ROW;
            g.fill(x, y, x + CMD_W, y + CMD_ROW, r % 2 == 0 ? ROW_A : ROW_B);
            // item
            slot(g, x + 1, y + 1);
            if (c.filter().isEmpty()) g.centeredText(this.font, "*", x + 10, y + 6, 0xFFD0D0D0);
            else g.item(c.filter(), x + 2, y + 2);
            // from -> to
            button(g, x + 24, y + 3, 20, 14, letter(c.from()), in(mx, my, x + 24, y + 3, 20, 14), 0);
            ItemStack worker = workerOn(i);
            if (worker.isEmpty()) g.text(this.font, "→", x + 47, y + 6, 0xFFFFFFFF, true);
            else { // the fish doing this job, small, bobbing along the arrow
                g.pose().pushMatrix();
                float bob = (float) Math.sin((System.currentTimeMillis() % 2000) / 2000.0 * Math.PI * 2) * 1.5F;
                g.pose().translate(x + 45, y + 5 + bob);
                g.pose().scale(0.6F, 0.6F);
                g.item(worker, 0, 0);
                g.pose().popMatrix();
            }
            button(g, x + 56, y + 3, 20, 14, letter(c.to()), in(mx, my, x + 56, y + 3, 20, 14), 0);
            // keep
            if (!(this.editKind == EDIT_KEEP && this.editTarget == i)) {
                String keep = c.keep() < 0 ? Component.translatable("screen.orefishfarm.pipe.all").getString()
                        : Component.translatable("screen.orefishfarm.pipe.keep", c.keep()).getString();
                button(g, x + 80, y + 3, 48, 14, this.font.plainSubstrByWidth(keep, 44), in(mx, my, x + 80, y + 3, 48, 14), 0);
            }
            // on / off
            button(g, x + 132, y + 3, 22, 14, c.on() ? "On" : "Off", in(mx, my, x + 132, y + 3, 22, 14), c.on() ? 0xFF3F8F4A : 0xFF7A4038);
            button(g, x + 158, y + 3, 10, 14, "▲", in(mx, my, x + 158, y + 3, 10, 14), 0);
            button(g, x + 169, y + 3, 10, 14, "▼", in(mx, my, x + 169, y + 3, 10, 14), 0);
            button(g, x + 183, y + 3, 12, 14, "x", in(mx, my, x + 183, y + 3, 12, 14), 0xFFA04038);
        }
        scrollbar(g, x + CMD_W - 2, y0, CMD_ROWS * CMD_ROW, this.cmdScroll, cmds.size(), CMD_ROWS);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        g.text(this.font, this.title, this.titleLabelX, this.titleLabelY, TEXT, true);
        g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
        g.text(this.font, Component.translatable("screen.orefishfarm.pipe.fish", this.menu.capacity, this.menu.pipeCount),
                PipeMenu.FISH_X, PipeMenu.FISH_Y - 10, TEXT, true);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mx, int my) {
        // Fish slots: what the fish is doing.
        if (this.hoveredSlot != null && this.hoveredSlot.index < PipeNet.MAX_FISH && this.hoveredSlot.hasItem() && this.menu.getCarried().isEmpty()) {
            List<Component> lines = new ArrayList<>(getTooltipFromContainerItem(this.hoveredSlot.getItem()));
            PipeMenu.FishView f = this.menu.fish[this.hoveredSlot.index];
            if (f != null) lines.add(1, fishStatus(f));
            g.setTooltipForNextFrame(this.font, lines, java.util.Optional.empty(), mx, my);
            return;
        }
        int lx = this.leftPos + LIST_X, ly = this.topPos + LIST_Y;
        if (in(mx, my, lx, ly, LIST_W, LIST_ROWS * ROW_H)) {
            int i = (my - ly) / ROW_H + this.listScroll;
            if (i >= 0 && i < this.menu.endpoints.size()) {
                g.setComponentTooltipForNextFrame(this.font, endpointTooltip(this.menu.endpoints.get(i)), mx, my);
                return;
            }
        }
        int cx = this.leftPos + CMD_X, cy = this.topPos + CMD_Y;
        if (in(mx, my, cx, cy, CMD_W, CMD_ROWS * CMD_ROW)) {
            int i = (my - cy) / CMD_ROW + this.cmdScroll;
            int rx = mx - cx;
            if (i >= 0 && i < this.menu.commands.size()) {
                PipeMenu.CommandView c = this.menu.commands.get(i);
                Component tip = null;
                if (rx < 20) {
                    if (!c.filter().isEmpty()) {
                        List<Component> lines = new ArrayList<>(getTooltipFromContainerItem(c.filter()));
                        lines.add(Component.translatable("screen.orefishfarm.pipe.filter_hint").withStyle(ChatFormatting.GRAY));
                        g.setTooltipForNextFrame(this.font, lines, java.util.Optional.empty(), mx, my);
                        return;
                    }
                    tip = Component.translatable("screen.orefishfarm.pipe.any_item");
                } else if (rx >= 24 && rx < 44) tip = endpointName(c.from());
                else if (rx >= 56 && rx < 76) tip = endpointName(c.to());
                else if (rx >= 80 && rx < 128) tip = Component.translatable("screen.orefishfarm.pipe.keep_hint");
                if (tip != null) {
                    g.setTooltipForNextFrame(this.font, tip, mx, my);
                    return;
                }
            }
        }
        super.extractTooltip(g, mx, my);
    }

    private List<Component> endpointTooltip(PipeMenu.EndpointView e) {
        List<Component> lines = new ArrayList<>();
        Block block = e.block() == null ? null : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(e.block());
        lines.add(Component.literal(e.letter() + (e.name().isEmpty() ? "" : "  " + e.name())).withStyle(ChatFormatting.WHITE));
        if (block != null) lines.add(block.getName().copy().withStyle(ChatFormatting.GRAY));
        var p = e.pos();
        MutableComponent where = Component.literal(p.getX() + ", " + p.getY() + ", " + p.getZ());
        if (e.face() >= 0) where.append(Component.literal(" (")).append(Component.translatable("screen.orefishfarm.pipe.side." + Direction.from3DDataValue(e.face()).getName())).append(")");
        lines.add(where.withStyle(ChatFormatting.DARK_GRAY));
        if (e.missing()) lines.add(Component.translatable("screen.orefishfarm.pipe.missing").withStyle(ChatFormatting.RED));
        else if (!e.loaded()) lines.add(Component.translatable("screen.orefishfarm.pipe.unloaded").withStyle(ChatFormatting.GOLD));
        else lines.add(Component.translatable("screen.orefishfarm.pipe.slots", e.used(), e.total()).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("screen.orefishfarm.pipe.rename_hint").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    private Component fishStatus(PipeMenu.FishView f) {
        Component what = f.cargo().isEmpty() ? Component.empty() : Component.literal(f.amount() + " ").append(f.cargo().getHoverName());
        Component where = endpointName(f.target());
        return (switch (f.state()) {
            case PipeNet.TO_SOURCE -> Component.translatable("screen.orefishfarm.pipe.fish.to_source", what, where);
            case PipeNet.TO_TARGET -> Component.translatable("screen.orefishfarm.pipe.fish.to_target", what, where);
            case PipeNet.RETURNING -> Component.translatable("screen.orefishfarm.pipe.fish.returning", what, where);
            case PipeNet.HOLDING -> Component.translatable("screen.orefishfarm.pipe.fish.holding", what);
            default -> Component.translatable("screen.orefishfarm.pipe.fish.idle");
        }).copy().withStyle(f.state() == PipeNet.HOLDING ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE);
    }

    private String letter(int id) {
        PipeMenu.EndpointView e = this.menu.endpoint(id);
        return e == null ? "-" : e.letter();
    }

    private Component endpointName(int id) {
        PipeMenu.EndpointView e = this.menu.endpoint(id);
        if (e == null) return Component.literal("-");
        if (!e.name().isEmpty()) return Component.literal(e.letter() + " " + e.name());
        Block block = e.block() == null ? null : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(e.block());
        return Component.literal(e.letter() + " ").append(block == null ? Component.literal("?") : block.getName());
    }

    // ================================================================== input

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent click, boolean twice) {
        double mxd = click.x(), myd = click.y();
        int button = click.button();
        int mx = (int) mxd, my = (int) myd;
        if (this.edit.isVisible()) {
            if (this.edit.mouseClicked(click, twice)) return true;
            commitEdit();
        }
        // New command
        int cx = this.leftPos + CMD_X;
        if (in(mx, my, cx + CMD_W - 14, this.topPos + 4, 14, 11)) {
            send(PipePackets.ADD, 0, 0);
            this.cmdScroll = Math.max(0, this.menu.commands.size() + 1 - CMD_ROWS);
            return true;
        }
        // Inventory list: rename
        int lx = this.leftPos + LIST_X, ly = this.topPos + LIST_Y;
        if (in(mx, my, lx, ly, LIST_W, LIST_ROWS * ROW_H)) {
            int i = (my - ly) / ROW_H + this.listScroll;
            if (i >= 0 && i < this.menu.endpoints.size()) {
                PipeMenu.EndpointView e = this.menu.endpoints.get(i);
                startEdit(EDIT_NAME, e.id(), lx + 35, ly + (i - this.listScroll) * ROW_H + 3, LIST_W - 38, e.name());
                return true;
            }
        }
        // Commands
        int cy = this.topPos + CMD_Y;
        if (in(mx, my, cx, cy, CMD_W, CMD_ROWS * CMD_ROW)) {
            int i = (my - cy) / CMD_ROW + this.cmdScroll;
            if (i >= 0 && i < this.menu.commands.size()) {
                int rx = mx - cx, ry = cy + (i - this.cmdScroll) * CMD_ROW;
                int step = button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT ? -1 : 1;
                if (rx < 20) PipePackets.edit(this.menu.containerId, PipePackets.FILTER, i, 0, "", this.menu.getCarried().copyWithCount(Math.min(1, this.menu.getCarried().getCount())));
                else if (rx >= 24 && rx < 44) send(PipePackets.FROM, i, step);
                else if (rx >= 56 && rx < 76) send(PipePackets.TO, i, step);
                else if (rx >= 80 && rx < 128) {
                    int keep = this.menu.commands.get(i).keep();
                    startEdit(EDIT_KEEP, i, cx + 81, ry + 4, 46, keep < 0 ? "" : String.valueOf(keep));
                } else if (rx >= 132 && rx < 154) send(PipePackets.TOGGLE, i, 0);
                else if (rx >= 158 && rx < 168) send(PipePackets.MOVE, i, -1);
                else if (rx >= 169 && rx < 179) send(PipePackets.MOVE, i, 1);
                else if (rx >= 183 && rx < 195) send(PipePackets.DELETE, i, 0);
                else return true;
                playClick();
                return true;
            }
        }
        return super.mouseClicked(click, twice);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double delta) {
        int lx = this.leftPos + LIST_X, ly = this.topPos + LIST_Y;
        if (in((int) mx, (int) my, lx, ly, LIST_W, LIST_ROWS * ROW_H)) {
            this.listScroll -= (int) Math.signum(delta);
            return true;
        }
        int cx = this.leftPos + CMD_X, cy = this.topPos + CMD_Y;
        if (in((int) mx, (int) my, cx, cy, CMD_W, CMD_ROWS * CMD_ROW)) {
            this.cmdScroll -= (int) Math.signum(delta);
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, delta);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent press) {
        int key = press.key();
        if (this.edit.isVisible() && this.edit.isFocused()) {
            if (key == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || key == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) {
                commitEdit();
                return true;
            }
            if (key == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
                stopEdit();
                return true;
            }
            this.edit.keyPressed(press);
            return true; // the inventory key etc. type into the box instead of closing the screen
        }
        return super.keyPressed(press);
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent typed) {
        if (this.edit.isVisible() && this.edit.isFocused()) return this.edit.charTyped(typed);
        return super.charTyped(typed);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
    }

    private void startEdit(int kind, int target, int x, int y, int w, String text) {
        this.editKind = kind;
        this.editTarget = target;
        this.edit.setX(x);
        this.edit.setY(y);
        this.edit.setWidth(w);
        this.edit.setResponder(s -> { // the number to keep: digits only
            String digits = s.replaceAll("\\D", "");
            if (this.editKind == EDIT_KEEP && !digits.equals(s)) this.edit.setValue(digits);
        });
        this.edit.setMaxLength(kind == EDIT_KEEP ? 7 : 24);
        this.edit.setValue(text);
        this.edit.setVisible(true);
        this.edit.setFocused(true);
        setFocused(this.edit);
    }

    private void commitEdit() {
        if (this.editKind == EDIT_NAME) PipePackets.edit(this.menu.containerId, PipePackets.RENAME, this.editTarget, 0, this.edit.getValue(), ItemStack.EMPTY);
        else if (this.editKind == EDIT_KEEP) {
            String v = this.edit.getValue().trim();
            int n = v.isEmpty() ? -1 : Integer.parseInt(v);
            send(PipePackets.KEEP, this.editTarget, n);
        }
        stopEdit();
    }

    private void stopEdit() {
        this.editKind = EDIT_NONE;
        this.edit.setVisible(false);
        this.edit.setFocused(false);
        setFocused(null);
    }

    private void send(int op, int a, int b) {
        PipePackets.edit(this.menu.containerId, op, a, b, "", ItemStack.EMPTY);
    }

    private void playClick() {
        if (this.minecraft != null) this.minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1F, 0.6F));
    }

    // ================================================================== bits

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    /** A dark box sunk into the water, lit along its lower edge. */
    private static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill) {
        g.fill(x, y, x + w, y + h, 0xFF050507);
        g.fill(x + 1, y + h - 1, x + w, y + h, 0xFF2F4D5E);
        g.fill(x + w - 1, y + 1, x + w, y + h, 0xFF2F4D5E);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    private static void slot(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF08141C);
        g.fill(x + 1, y + 17, x + 18, y + 18, 0xFF6FA3BA);
        g.fill(x + 17, y + 1, x + 18, y + 18, 0xFF6FA3BA);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF163B50);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String text, boolean hover, int tint) {
        int face = tint != 0 ? tint : BUTTON;
        if (hover) face = brighter(face);
        g.fill(x, y, x + w, y + h, 0xFF0A1A24);
        g.fill(x, y, x + w - 1, y + h - 1, brighter(brighter(brighter(face))));
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, face);
        g.centeredText(this.font, text, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
    }

    private static int brighter(int c) {
        int r = Math.min(255, ((c >> 16) & 0xFF) + 30), gg = Math.min(255, ((c >> 8) & 0xFF) + 30), b = Math.min(255, (c & 0xFF) + 30);
        return 0xFF000000 | r << 16 | gg << 8 | b;
    }

    /** The inventory's letter in a little coloured box. */
    private void badge(GuiGraphicsExtractor g, int x, int y, String letter) {
        float hue = ((letter.hashCode() * 0x9E3779B9) >>> 8 & 0xFFFF) / 65535F;
        int c = 0xFF000000 | Mth.hsvToRgb(hue, 0.55F, 0.75F);
        g.fill(x, y, x + 14, y + 14, 0xFF202020);
        g.fill(x + 1, y + 1, x + 13, y + 13, c);
        g.centeredText(this.font, letter.length() > 2 ? letter.substring(0, 2) : letter, x + 7, y + 3, 0xFFFFFFFF);
    }

    private static void scrollbar(GuiGraphicsExtractor g, int x, int y, int h, int scroll, int total, int shown) {
        if (total <= shown) return;
        int bar = Math.max(8, h * shown / total);
        int top = y + (h - bar) * scroll / Math.max(1, total - shown);
        g.fill(x, y, x + 2, y + h, 0xFF1D3A4A);
        g.fill(x, top, x + 2, top + bar, 0xFF8FC0D4);
    }
}
