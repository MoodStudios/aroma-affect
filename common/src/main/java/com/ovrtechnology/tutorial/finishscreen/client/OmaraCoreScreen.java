package com.ovrtechnology.tutorial.finishscreen.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * "Explore Omara Core 10": the device, its price, its tech specs and how it works, from Colin's
 * mockup. The specs and the price are the mockup's; the device is drawn in code until there is a
 * pixel render of it.
 */
public class OmaraCoreScreen extends OvrInfoScreen {

    private static final String[][] SPECS = {
            {"Scent channels", "10"},
            {"Scent mixing", "Up to 3 at once"},
            {"Display modes", "Burst or continuous"},
            {"Time to perception", "1000 ms"},
            {"Time to clear", "1000 ms"},
            {"Diffusing distance", "24 in (61 cm)"},
            {"Connectivity", "Wi-Fi, Bluetooth, Serial"},
            {"Power", "Wired (wall AC)"},
            {"Size", "6 x 6 in dia (15 x 15 cm)"},
            {"Weight", "2 lb (0.9 kg)"},
            {"Cartridges", "10 included, ~120 hrs"},
            {"Works with", "PC games and mods"},
    };

    private static final String[][] HOW_IT_WORKS = {
            {"Part of the game", "Scent fires on real in-game", "events, not screen guesses."},
            {"Fast in. Fast out.", "Clears in about a second.", "No lingering scent at 2 ft."},
            {"Built for the whole game", "10 cartridges, about 120", "hours of play."},
            {"Made for your desktop", "Adjustable throw aims scent", "at you, not the room."},
            {"Wired or wireless", "USB, Bluetooth or Wi-Fi.", "No setup rebuild."},
            {"Safe to breathe", "Made with master perfumers.", "IFRA and EU allergen tested."},
    };

    private static final int TOP = 60;
    private static final int BOTTOM = 243;

    public OmaraCoreScreen(TutorialFinishScreen parent) {
        super(parent, "Omara Core 10", "Scent display for PC games and mods");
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
                Button.builder(Component.literal("Explore the Scents"),
                        btn -> mc().setScreen(new ExploreScentsScreen(parent))).bounds(x + w + gap, y, w, h).build()
        };
    }

    @Override
    protected void renderPage(GuiGraphics g, int mouseX, int mouseY) {
        int left = 31;
        int top = TOP + 6;

        // Device
        text(g, "Omara Core 10", left, top, 0.7f, LABEL, false);
        slot(g, left, top + 8, left + 150, top + 64, 0xFF9A9A9A);
        drawDevice(g, left + 75, top + 32);

        // Price
        int py = top + 68;
        slot(g, left, py, left + 150, py + 42, 0xFF9A9A9A);
        text(g, "$179", left + 4, py + 4, 1.5f, 0xFFFFFF55, true);
        text(g, "launch bundle", left + 8 + font().width("$179") * 1.5f, py + 8, 0.7f, 0xFFFFFFFF, false);
        text(g, "Reserve today for $20", left + 4, py + 18, 0.6f, 0xFFF0F0F0, false);
        text(g, "applied to your purchase", left + 4, py + 24.5f, 0.6f, 0xFFF0F0F0, false);
        text(g, "Scan to reserve >", left + 4, py + 32, 0.6f, 0xFF55FF55, false);
        g.fill(left + 112, py + 3, left + 147, py + 39, 0xFFFFFFFF);
        image(g, QR, left + 113, py + 4, 33, 56, 56);

        // Tech specs
        int sx = left + 158;
        int sw = CANVAS_W - 31 - sx;
        text(g, "Tech Specs", sx, top, 0.7f, LABEL, false);
        slot(g, sx, top + 8, sx + sw, top + 8 + SPECS.length * 8 + 2, 0xFF8B8B8B);
        for (int i = 0; i < SPECS.length; i++) {
            float ry = top + 9 + i * 8;
            if (i % 2 == 0) g.fill(sx + 1, (int) ry, sx + sw - 1, (int) ry + 8, 0xFF7E7E7E);
            text(g, SPECS[i][0], sx + 4, ry + 1.5f, 0.6f, 0xFFF0F0F0, false);
            rightAligned(g, SPECS[i][1], sx + sw - 4, ry + 1.5f, 0.6f, 0xFFFFFFFF);
        }
        int boxY = top + 8 + SPECS.length * 8 + 6;
        text(g, "In the box", sx, boxY, 0.7f, LABEL, false);
        text(g, "Omara Core 10, 10 scent cartridges, power cord, Omara Scent Studio app",
                sx, boxY + 8, 0.6f, 0xFF202020, false);

        // How it works
        int hy = py + 46;
        text(g, "How it works", left, hy, 0.7f, LABEL, false);
        int cardW = (CANVAS_W - 31 - left - 8) / 3;
        for (int i = 0; i < HOW_IT_WORKS.length; i++) {
            int cx = left + (i % 3) * (cardW + 4);
            int cy = hy + 8 + (i / 3) * 26;
            g.fill(cx, cy, cx + cardW, cy + 24, 0xFF5A2D9A);
            g.fill(cx + 1, cy + 1, cx + cardW - 1, cy + 23, 0xFF14081F);
            text(g, HOW_IT_WORKS[i][0], cx + 4, cy + 3, 0.65f, 0xFFFFFF55, false);
            text(g, HOW_IT_WORKS[i][1], cx + 4, cy + 10, 0.6f, 0xFFFFFFFF, false);
            text(g, HOW_IT_WORKS[i][2], cx + 4, cy + 16, 0.6f, 0xFFFFFFFF, false);
        }
    }

    /** A pixel puck: white top, the scent outlet ring and its blue light, a shaded side. */
    private static void drawDevice(GuiGraphics g, int cx, int cy) {
        ellipse(g, cx, cy + 8, 30, 12, 0xFFB9B9B9);           // bottom edge
        g.fill(cx - 30, cy, cx + 30, cy + 8, 0xFFD4D4D4);     // side
        g.fill(cx - 30, cy + 2, cx + 30, cy + 8, 0xFFC9C9C9);
        ellipse(g, cx, cy, 30, 12, 0xFFF4F4F4);               // top
        ellipse(g, cx, cy, 19, 7, 0xFFDADADA);                // outlet ring
        ellipse(g, cx, cy, 16, 6, 0xFFE9E9E9);
        ellipse(g, cx, cy, 4, 2, 0xFF3FA9F5);                 // light
    }

    private static void ellipse(GuiGraphics g, int cx, int cy, int rx, int ry, int color) {
        for (int dy = -ry; dy <= ry; dy++) {
            int half = (int) Math.round(rx * Math.sqrt(1.0 - (dy * dy) / (double) (ry * ry)));
            g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, color);
        }
    }
}
