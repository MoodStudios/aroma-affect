package com.ovrtechnology.tutorial.finishscreen.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * "Explore the Scents": the 16 scents of the cassette in two rows, with what each one smells like
 * on hover, from Colin's mockup. Clicking one puffs it on the device, so a visitor can smell any
 * of them from here. The tiles show a block that goes with the scent until there is scent art.
 */
public class ExploreScentsScreen extends OvrInfoScreen {

    /** A scent of the cassette and the block shown for it. Also the deck of Aroma Match. */
    public record Scent(String id, Item icon) {
        /** The name the device knows it by, e.g. "Savory Spice". */
        public String deviceName() {
            return Component.translatable("scent.aromaaffect." + id).getString();
        }
    }

    public static final List<Scent> SCENTS = List.of(
            new Scent("winter", Items.SNOW_BLOCK),
            new Scent("barnyard", Items.HAY_BLOCK),
            new Scent("sweet", Items.CAKE),
            new Scent("floral", Items.FLOWERING_AZALEA_LEAVES),
            new Scent("beach", Items.SAND),
            new Scent("kindred", Items.ACACIA_PLANKS),
            new Scent("petrichor", Items.GRAVEL),
            new Scent("marine", Items.PRISMARINE),
            new Scent("evergreen", Items.SPRUCE_LEAVES),
            new Scent("terra_silva", Items.GRASS_BLOCK),
            new Scent("citrus", Items.HONEYCOMB_BLOCK),
            new Scent("desert", Items.SANDSTONE),
            new Scent("savory_spice", Items.SMOKER),
            new Scent("timber", Items.OAK_LOG),
            new Scent("smoky", Items.CAMPFIRE),
            new Scent("machina", Items.PISTON)
    );

    private static final int TOP = 66;
    private static final int TILE = 38;
    private static final int PITCH = 51;
    private static final int GRID_X = 30 + (CANVAS_W - 60 - (PITCH * 7 + TILE)) / 2;
    private static final int GRID_Y = TOP + 16;
    private static final int ROW_PITCH = 54;
    private static final int BOTTOM = GRID_Y + ROW_PITCH * 2 + 40;
    private static final int PUFF_TICKS = 30;

    /** For screenshots: the tile to show as hovered, or -1 to follow the mouse. */
    public static int previewHover = -1;

    private int hovered = -1;
    private int puffed = -1;
    private int puffTicks = 0;

    public ExploreScentsScreen(TutorialFinishScreen parent) {
        super(parent, "Explore the Scents", "16 scents in the Common Scents Cassette");
    }

    @Override
    protected int panelTop() {
        return TOP;
    }

    @Override
    protected int panelBottom() {
        return BOTTOM;
    }

    @Override
    protected Button[] pageButtons(int x, int y, int w, int h) {
        int gap = Math.round(4 * scale);
        return new Button[]{
                Button.builder(Component.literal("< Back"), btn -> onClose()).bounds(x, y, w, h).build(),
                Button.builder(Component.literal("Explore Omara Core 10"),
                        btn -> mc().setScreen(new OmaraCoreScreen(parent))).bounds(x + w + gap, y, w, h).build()
        };
    }

    @Override
    public void tick() {
        super.tick();
        if (puffTicks > 0) puffTicks--;
    }

    private static int tileX(int index) {
        return GRID_X + (index % 8) * PITCH;
    }

    private static int tileY(int index) {
        return GRID_Y + (index / 8) * ROW_PITCH;
    }

    private static int tileAt(int x, int y) {
        for (int i = 0; i < SCENTS.size(); i++) {
            if (x >= tileX(i) && x < tileX(i) + TILE && y >= tileY(i) && y < tileY(i) + TILE) return i;
        }
        return -1;
    }

    @Override
    protected void renderPage(GuiGraphics g, int mouseX, int mouseY) {
        text(g, "Scent Library", 31, TOP + 6, 0.7f, LABEL, false);
        hovered = previewHover >= 0 ? previewHover : tileAt(mouseX, mouseY);

        for (int i = 0; i < SCENTS.size(); i++) {
            Scent scent = SCENTS.get(i);
            int x = tileX(i);
            int y = tileY(i);
            boolean lit = i == hovered || (i == puffed && puffTicks > 0);
            if (lit) g.fill(x - 1, y - 1, x + TILE + 1, y + TILE + 1, 0xFFFFFFFF);
            slot(g, x, y, x + TILE, y + TILE, i == hovered ? 0xFFA0A0A0 : SLOT);

            g.pose().pushMatrix();
            g.pose().translate(x + 3, y + 3);
            g.pose().scale(2.0f, 2.0f);
            g.renderItem(new ItemStack(scent.icon()), 0, 0);
            g.pose().popMatrix();

            String number = String.format("%02d", i + 1);
            text(g, number, x + TILE - 2 - font().width(number) * 0.7f, y + TILE - 8, 0.7f, 0xFFFFFFFF, true);
            centered(g, name(scent).getString(), x + TILE / 2.0f, y + TILE + 3, 0.7f, LABEL, false);
        }

        // What to do, where it can't be missed: a band like the How it works cards, with the
        // same mouse icon as the hints in the game
        String call = "Click a scent to smell it!";
        float callSize = 1.0f;
        int iconW = 8;
        float callW = iconW + 5 + font().width(call) * callSize;
        int bandY = GRID_Y + ROW_PITCH * 2 + 4;
        int bandX1 = (int) (CANVAS_W / 2.0f - callW / 2.0f) - 8;
        int bandX2 = (int) (CANVAS_W / 2.0f + callW / 2.0f) + 8;
        g.fill(bandX1, bandY, bandX2, bandY + 15, 0xFF5A2D9A);
        g.fill(bandX1 + 1, bandY + 1, bandX2 - 1, bandY + 14, 0xFF14081F);
        float callX = CANVAS_W / 2.0f - callW / 2.0f;
        com.ovrtechnology.tutorial.demo.client.DemoAreaHintHud.drawMouse(g, (int) callX, bandY + 2, 0xFF);
        text(g, call, callX + iconW + 5, bandY + 4, callSize, 0xFFFFFF55, true);

        centered(g, "Omara Core 10 holds any 10 at a time. Swap cartridges anytime.",
                CANVAS_W / 2.0f, bandY + 19, 0.85f, LABEL, false);
    }

    @Override
    protected void renderOnTop(GuiGraphics g, int mouseX, int mouseY) {
        if (hovered < 0) return;
        Scent scent = SCENTS.get(hovered);
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(name(scent).copy().withStyle(Style.EMPTY.withColor(0xFFFF55)).getVisualOrderText());
        lines.addAll(font().split(Component.translatable("scent.aromaaffect." + scent.id() + ".description"), 170));
        lines.add(Component.literal(String.format("Common Scents Cassette #%02d", hovered + 1))
                .withStyle(Style.EMPTY.withColor(0x5555FF)).getVisualOrderText());
        lines.add(Component.literal("Click to smell it").withStyle(Style.EMPTY.withColor(0xAAAAAA)).getVisualOrderText());
        int x = mouseX;
        int y = mouseY;
        if (previewHover >= 0) {
            x = Math.round(offsetX + (tileX(hovered) + TILE - 4) * scale);
            y = Math.round(offsetY + (tileY(hovered) + 4) * scale);
        }
        g.setTooltipForNextFrame(font(), lines, x, y);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        int index = tileAt(canvasX(event.x()), canvasY(event.y()));
        if (index < 0) return false;
        puff(index);
        return true;
    }

    /** Smells the scent on the device, the same way a scent zone does. */
    public void puff(int index) {
        puffed = index;
        puffTicks = PUFF_TICKS;
        com.ovrtechnology.tutorial.scentzone.client.TutorialScentZoneClient.onZoneTrigger(
                name(SCENTS.get(index)).getString(), 1.0, "explore_scents");
    }

    private static Component name(Scent scent) {
        return Component.translatable("scent.aromaaffect." + scent.id());
    }
}
