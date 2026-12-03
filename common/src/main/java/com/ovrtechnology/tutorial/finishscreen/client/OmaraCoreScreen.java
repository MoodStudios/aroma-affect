package com.ovrtechnology.tutorial.finishscreen.client;

import com.ovrtechnology.AromaAffect;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * "Explore Omara Core 10": the device, its price, its tech specs and how it works. The layout is
 * Colin's mockup; the words, numbers and the device render come from OVR's product page
 * (ovrtechnology.com/products/omara-core10-scent-display), and the QR code opens that page.
 */
public class OmaraCoreScreen extends OvrInfoScreen {

    /** OVR's 3/4 render of the device, pixelated on the render's own gray background. */
    private static final ResourceLocation DEVICE =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "textures/gui/tutorial/omara_core10.png");
    private static final int DEVICE_TEX_W = 145;
    private static final int DEVICE_TEX_H = 62;
    /** Background of the render, so the box around it matches. */
    private static final int DEVICE_BG = 0xFFB3B3B3;
    /** Opens the product page, one texel per module. */
    private static final ResourceLocation PRODUCT_QR =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "textures/gui/tutorial/qr_omara_core10.png");
    private static final int QR_TEX = 33;

    private static final String[][] SPECS = {
            {"Scent channels", "10 cartridges"},
            {"Scent mixing", "Up to 3 at once"},
            {"Display modes", "Burst or continuous"},
            {"Time to perception", "1000 ms"},
            {"Time to clear", "1000 ms"},
            {"Diffusing distance", "Up to 24 in (61 cm)"},
            {"Ready time", "About 10 s once connected"},
            {"Connectivity", "Wi-Fi, Bluetooth or USB"},
            {"Power", "Wired (wall AC)"},
            {"Size", "About 6 x 6 in (15 x 15 cm)"},
            {"Weight", "About 2 lb (0.9 kg)"},
            {"Scent use", "About 120 hours"},
            {"Works with", "PC games and mods"},
    };

    private static final String[][] HOW_IT_WORKS = {
            {"Part of the game", "Scent follows what happens in", "the game, not screen guesses."},
            {"Fast in. Fast out.", "Perceived in 1 s, clears in 1 s.", "No lingering scent at 2 ft in testing."},
            {"Built for the whole game", "10 cartridges, about 120", "hours of scent use."},
            {"Made for your desktop", "Adjustable throw aims scent", "at you, not the room."},
            {"Wired or wireless", "USB, Bluetooth or Wi-Fi.", "No setup rebuild."},
            {"Safe to breathe", "Made with master perfumers.", "IFRA and EU allergen tested."},
    };

    private static final int TOP = 60;
    private static final int BOTTOM = 243;
    private static final int SPEC_ROW = 7;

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
        // Drawn 1:1 on the canvas so the pixels stay even
        slot(g, left, top + 8, left + DEVICE_TEX_W + 2, top + 8 + DEVICE_TEX_H + 2, DEVICE_BG);
        image(g, DEVICE, left + 1, top + 9, DEVICE_TEX_W, DEVICE_TEX_W, DEVICE_TEX_H);
        rightAligned(g, "Render, final product may change", left + DEVICE_TEX_W + 2, top + 1.5f, 0.45f, 0xFF6A6A6A);

        // Price
        int py = top + 75;
        slot(g, left, py, left + DEVICE_TEX_W + 2, py + 43, 0xFF6E6E6E);
        text(g, "$179", left + 4, py + 3, 1.5f, 0xFFFFFF55, true);
        text(g, "launch bundle", left + 8 + font().width("$179") * 1.5f, py + 7, 0.7f, 0xFFFFFFFF, false);
        text(g, "Reserve today for $20,", left + 4, py + 16, 0.6f, 0xFFF0F0F0, false);
        text(g, "the other $159 in early 2027", left + 4, py + 22.5f, 0.6f, 0xFFF0F0F0, false);
        text(g, "Scan to reserve >", left + 4, py + 32, 0.6f, 0xFF55FF55, false);
        // Four modules of white around the code (the QR quiet zone), which is drawn 1:1
        g.fill(left + 105, py + 1, left + 146, py + 42, 0xFFFFFFFF);
        image(g, PRODUCT_QR, left + 109, py + 5, QR_TEX, QR_TEX, QR_TEX);

        // Tech specs
        int sx = left + 158;
        int sw = CANVAS_W - 31 - sx;
        text(g, "Tech Specs", sx, top, 0.7f, LABEL, false);
        slot(g, sx, top + 8, sx + sw, top + 8 + SPECS.length * SPEC_ROW + 2, 0xFF8B8B8B);
        for (int i = 0; i < SPECS.length; i++) {
            float ry = top + 9 + i * SPEC_ROW;
            if (i % 2 == 0) g.fill(sx + 1, (int) ry, sx + sw - 1, (int) ry + SPEC_ROW, 0xFF7E7E7E);
            text(g, SPECS[i][0], sx + 4, ry + 1, 0.6f, 0xFFF0F0F0, false);
            rightAligned(g, SPECS[i][1], sx + sw - 4, ry + 1, 0.6f, 0xFFFFFFFF);
        }
        int boxY = top + 8 + SPECS.length * SPEC_ROW + 5;
        text(g, "In the box", sx, boxY, 0.7f, LABEL, false);
        text(g, "Omara Core 10, 10 scent cartridges, desk stand, power cord", sx, boxY + 7, 0.6f, 0xFF202020, false);
        text(g, "and the Omara Scent Studio app", sx, boxY + 13, 0.6f, 0xFF202020, false);

        // How it works
        int hy = py + 45;
        text(g, "How it works", left, hy, 0.7f, LABEL, false);
        int cardW = (CANVAS_W - 31 - left - 8) / 3;
        for (int i = 0; i < HOW_IT_WORKS.length; i++) {
            int cx = left + (i % 3) * (cardW + 4);
            int cy = hy + 8 + (i / 3) * 25;
            g.fill(cx, cy, cx + cardW, cy + 22, 0xFF5A2D9A);
            g.fill(cx + 1, cy + 1, cx + cardW - 1, cy + 21, 0xFF14081F);
            text(g, HOW_IT_WORKS[i][0], cx + 4, cy + 3, 0.65f, 0xFFFFFF55, false);
            text(g, HOW_IT_WORKS[i][1], cx + 4, cy + 9.5f, 0.6f, 0xFFFFFFFF, false);
            text(g, HOW_IT_WORKS[i][2], cx + 4, cy + 15, 0.6f, 0xFFFFFFFF, false);
        }
    }
}
