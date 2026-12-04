package com.ovrtechnology.tutorial.finishscreen.client;

import com.ovrtechnology.AromaAffect;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * "Explore Omara Core 10": a large render of the device with what's in the box and the launch
 * bundle under it, how it works beside it, and the tech specs in a box that opens over the page.
 * Laid out from Jerry's Dec 3 notes; the words and numbers come from OVR's product page
 * (ovrtechnology.com/products/omara-core10-scent-display).
 */
public class OmaraCoreScreen extends OvrInfoScreen {

    /** OVR's 3/4 render of the device, pixelated on the render's own gray background. */
    private static final ResourceLocation DEVICE =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "textures/gui/tutorial/omara_core10.png");
    private static final int DEVICE_TEX_W = 206;
    private static final int DEVICE_TEX_H = 110;
    /** Background of the render, so the box around it matches. */
    private static final int DEVICE_BG = 0xFFB3B3B3;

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
            {"Part of the game", "Scent follows what happens in the game,", "not guesses from the screen."},
            {"Fast in. Fast out.", "Perceived in 1 s, clears in 1 s.", "No lingering scent at 2 ft in testing."},
            {"Built for the whole game", "10 cartridges, about 120 hours", "of scent use."},
            {"Made for your desktop", "An adjustable throw aims the scent", "at you, not the room."},
            {"Wired or wireless", "USB, Bluetooth or Wi-Fi.", "No need to rebuild your setup."},
            {"Safe to breathe", "Made with master perfumers.", "IFRA and EU allergen tested."},
    };

    private static final int TOP = 60;
    private static final int BOTTOM = 243;
    private static final int LEFT = 31;
    private static final int RIGHT_X = LEFT + DEVICE_TEX_W + 2 + 10;
    private static final int RIGHT_W = CANVAS_W - 31 - RIGHT_X;
    private static final int BULLET_H = 22;
    /** The Tech Specs button, in canvas coordinates. */
    private static final int SPECS_BUTTON_Y = TOP + 6 + 8 + HOW_IT_WORKS.length * BULLET_H + 2 + 5;
    private static final int SPECS_BUTTON_H = 17;
    private static final int SPEC_ROW = 9;

    private boolean specsOpen = false;
    private Button specsButton;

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
    protected void init() {
        super.init();
        specsButton = addRenderableWidget(Button.builder(Component.literal("Tech Specs"), btn -> specsOpen = true)
                .bounds(Math.round(offsetX + RIGHT_X * scale), Math.round(offsetY + SPECS_BUTTON_Y * scale),
                        Math.round(RIGHT_W * scale), Math.round(SPECS_BUTTON_H * scale))
                .build());
    }

    @Override
    protected void renderPage(GuiGraphics g, int mouseX, int mouseY) {
        int top = TOP + 6;

        // Device render, drawn 1:1 so its pixels stay even
        text(g, "Omara Core 10", LEFT, top, 0.7f, LABEL, false);
        rightAligned(g, "Render, final product may change", LEFT + DEVICE_TEX_W + 2, top + 1.5f, 0.45f, 0xFF6A6A6A);
        slot(g, LEFT, top + 8, LEFT + DEVICE_TEX_W + 2, top + 8 + DEVICE_TEX_H + 2, DEVICE_BG);
        image(g, DEVICE, LEFT + 1, top + 9, DEVICE_TEX_W, DEVICE_TEX_W, DEVICE_TEX_H);

        // In the box
        int boxY = top + 8 + DEVICE_TEX_H + 2 + 3;
        text(g, "In the box", LEFT, boxY, 0.7f, LABEL, false);
        text(g, "Omara Core 10, 10 scent cartridges, desk stand,", LEFT, boxY + 7, 0.6f, 0xFF202020, false);
        text(g, "power cord and the Omara Scent Studio app", LEFT, boxY + 13, 0.6f, 0xFF202020, false);

        // Launch bundle, at the bottom of the left column
        int py = boxY + 22;
        slot(g, LEFT, py, LEFT + DEVICE_TEX_W + 2, BOTTOM - 4, 0xFF6E6E6E);
        text(g, "$179", LEFT + 4, py + 4, 1.5f, 0xFFFFFFFF, true);
        float after = LEFT + 8 + font().width("$179") * 1.5f;
        text(g, "Launch Bundle", after, py + 4, 0.9f, 0xFFFFFFFF, true);
        text(g, "Preorder Today", after, py + 13, 0.7f, 0xFF55FF55, false);
        text(g, "See Store Staff for details", LEFT + 4, py + 21, 0.65f, 0xFFF0F0F0, false);

        // How it works: six points down the right side
        text(g, "How it works", RIGHT_X, top, 0.7f, LABEL, false);
        int listY = top + 8;
        slot(g, RIGHT_X, listY, RIGHT_X + RIGHT_W, listY + HOW_IT_WORKS.length * BULLET_H + 2, 0xFF8B8B8B);
        for (int i = 0; i < HOW_IT_WORKS.length; i++) {
            int ry = listY + 1 + i * BULLET_H;
            if (i % 2 == 0) g.fill(RIGHT_X + 1, ry, RIGHT_X + RIGHT_W - 1, ry + BULLET_H, 0xFF7E7E7E);
            g.fill(RIGHT_X + 5, ry + 5, RIGHT_X + 8, ry + 8, 0xFFFFFFFF);
            // White, not yellow: yellow on the gray stripes was hard to read (Jerry, Dec 4)
            text(g, HOW_IT_WORKS[i][0], RIGHT_X + 12, ry + 3, 0.8f, 0xFFFFFFFF, true);
            text(g, HOW_IT_WORKS[i][1], RIGHT_X + 12, ry + 10.5f, 0.6f, 0xFFF0F0F0, false);
            text(g, HOW_IT_WORKS[i][2], RIGHT_X + 12, ry + 16, 0.6f, 0xFFF0F0F0, false);
        }
    }

    /** The tech specs box over the page, like a large tooltip, while it is open. */
    @Override
    protected void renderOnTop(GuiGraphics g, int mouseX, int mouseY) {
        // Widgets are drawn before the panel, so this one, which sits on the panel, again on top
        if (specsButton != null) specsButton.render(g, mouseX, mouseY, 0.0f);
        if (!specsOpen) return;
        g.fill(-100, -100, this.width + 100, this.height + 100, 0xB0000000);
        g.pose().pushMatrix();
        g.pose().translate(offsetX, offsetY);
        g.pose().scale(scale, scale);

        int w = 250;
        int h = 22 + SPECS.length * SPEC_ROW + 14;
        int x = (CANVAS_W - w) / 2;
        int y = (CANVAS_H - h) / 2;
        // Tooltip colors: near-black fill with a purple border
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xF0100010);
        g.fill(x, y, x + w, y + 1, 0xFF5000FF);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF28007F);
        g.fill(x, y + 1, x + 1, y + h - 1, 0xFF5000FF);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, 0xFF28007F);

        centered(g, "Omara Core 10 Tech Specs", CANVAS_W / 2.0f, y + 6, 1.0f, 0xFFFFFF55, true);
        for (int i = 0; i < SPECS.length; i++) {
            float ry = y + 20 + i * SPEC_ROW;
            if (i % 2 == 0) g.fill(x + 4, (int) ry - 1, x + w - 4, (int) ry + SPEC_ROW - 1, 0x30FFFFFF);
            text(g, SPECS[i][0], x + 8, ry + 0.5f, 0.75f, 0xFFDDDDDD, false);
            rightAligned(g, SPECS[i][1], x + w - 8, ry + 0.5f, 0.75f, 0xFFFFFFFF);
        }
        centered(g, "Click anywhere to close", CANVAS_W / 2.0f, y + h - 10, 0.6f, 0xFFAAAAAA, false);
        g.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (specsOpen) {
            specsOpen = false;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (specsOpen && event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            specsOpen = false;
            return true;
        }
        return super.keyPressed(event);
    }

    public boolean isSpecsOpen() {
        return specsOpen;
    }
}
