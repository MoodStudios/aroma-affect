package com.ovrtechnology.tutorial.finishscreen.client;

import com.ovrtechnology.AromaAffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The pages the end screen opens (Omara Core 10, Explore the Scents): the world dimmed behind,
 * the OVR logo with a title, a Minecraft-style panel and a row of buttons, as in Colin's mockups.
 * <p>
 * Everything is laid out on a 480x270 canvas scaled to the screen, which is the GUI size of a
 * 1080p kiosk at the automatic GUI scale. With nobody touching it the page goes back to the end
 * screen, so the station's countdown to a new game keeps running.
 */
abstract class OvrInfoScreen extends Screen {

    protected static final int CANVAS_W = 480;
    protected static final int CANVAS_H = 270;

    static final ResourceLocation OVR_LOGO =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "textures/gui/tutorial/ovr_logo.png");
    private static final int OVR_TEX_W = 881;
    private static final int OVR_TEX_H = 396;
    private static final ResourceLocation MOOD_LOGO =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "textures/gui/tutorial/moodlogo.png");
    private static final int MOOD_TEX_W = 735;
    private static final int MOOD_TEX_H = 289;
    static final ResourceLocation QR =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "textures/gui/tutorial/qr_left.png");

    /** Panel colors, the same as a vanilla container. */
    protected static final int PANEL = 0xFFC6C6C6;
    protected static final int PANEL_LIGHT = 0xFFFFFFFF;
    protected static final int PANEL_DARK = 0xFF555555;
    protected static final int SLOT = 0xFF8B8B8B;
    protected static final int SLOT_DARK = 0xFF373737;
    protected static final int LABEL = 0xFF404040;

    private static final int IDLE_TICKS = 20 * 60;

    protected final TutorialFinishScreen parent;
    private final String subtitle;
    private int idleTicks = 0;
    private Boolean hudHiddenBefore = null;

    // Canvas to screen
    protected float scale = 1.0f;
    protected float offsetX = 0;
    protected float offsetY = 0;

    protected OvrInfoScreen(TutorialFinishScreen parent, String title, String subtitle) {
        super(Component.literal(title));
        this.parent = parent;
        this.subtitle = subtitle;
    }

    /** Where the panel starts and ends on the canvas, and so where the buttons go. */
    protected abstract int panelTop();

    protected abstract int panelBottom();

    /** The page inside the panel, in canvas coordinates; mouse too. */
    protected abstract void renderPage(GuiGraphics g, int mouseX, int mouseY);

    /** The two buttons beside Keep Playing: [left, middle]. */
    protected abstract Button[] pageButtons(int x, int y, int w, int h);

    @Override
    protected void init() {
        super.init();
        hideHud();
        scale = Math.min(this.width / (float) CANVAS_W, this.height / (float) CANVAS_H);
        offsetX = (this.width - CANVAS_W * scale) / 2.0f;
        offsetY = (this.height - CANVAS_H * scale) / 2.0f;

        int w = Math.round(150 * scale);
        int gap = Math.round(4 * scale);
        int x = Math.round(offsetX + (CANVAS_W * scale - (w * 3 + gap * 2)) / 2.0f);
        int y = Math.round(offsetY + (panelBottom() + 4) * scale);
        Button[] buttons = pageButtons(x, y, w, 20);
        for (Button button : buttons) addRenderableWidget(button);
        Button keepPlaying = Button.builder(Component.literal("§eKeep Playing"), btn -> parent.keepPlaying())
                .bounds(x + (w + gap) * 2, y, w, 20).build();
        addRenderableWidget(keepPlaying);
    }

    @Override
    public void tick() {
        super.tick();
        if (++idleTicks > IDLE_TICKS && this.minecraft != null) {
            this.minecraft.setScreen(parent);
        }
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        idleTicks = 0;
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        idleTicks = 0;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        idleTicks = 0;
        return super.keyPressed(event);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(-100, -100, this.width + 100, this.height + 100, 0xC0000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.pose().pushMatrix();
        g.pose().translate(offsetX, offsetY);
        g.pose().scale(scale, scale);
        drawPoweredBy(g);
        drawHeader(g);
        panel(g, 24, panelTop(), CANVAS_W - 24, panelBottom());
        renderPage(g, canvasX(mouseX), canvasY(mouseY));
        g.pose().popMatrix();
        renderOnTop(g, mouseX, mouseY);
    }

    /** Tooltips and the like, in screen coordinates after the page. */
    protected void renderOnTop(GuiGraphics g, int mouseX, int mouseY) {
    }

    protected int canvasX(double mouseX) {
        return (int) Math.floor((mouseX - offsetX) / scale);
    }

    protected int canvasY(double mouseY) {
        return (int) Math.floor((mouseY - offsetY) / scale);
    }

    private void drawHeader(GuiGraphics g) {
        int logoW = 64;
        int logoH = Math.round(logoW * OVR_TEX_H / (float) OVR_TEX_W);
        image(g, OVR_LOGO, (CANVAS_W - logoW) / 2.0f, 4, logoW, OVR_TEX_W, OVR_TEX_H);
        centered(g, this.title.getString(), CANVAS_W / 2.0f, 4 + logoH + 3, 1.5f, 0xFFFFFFFF, true);
        centered(g, subtitle, CANVAS_W / 2.0f, 4 + logoH + 18, 0.75f, 0xFFDDDDDD, false);
    }

    private void drawPoweredBy(GuiGraphics g) {
        int moodW = 42;
        float moodX = CANVAS_W - moodW - 8;
        centered(g, "Powered by", moodX + moodW / 2.0f, 6, 0.6f, 0xFFFFFFFF, false);
        image(g, MOOD_LOGO, moodX, 12, moodW, MOOD_TEX_W, MOOD_TEX_H);
    }

    // ── Drawing helpers, canvas coordinates ──────────────────────────────────

    /** A raised panel like a vanilla container. */
    protected static void panel(GuiGraphics g, int x1, int y1, int x2, int y2) {
        g.fill(x1, y1, x2, y2, PANEL_DARK);
        g.fill(x1, y1, x2 - 1, y2 - 1, PANEL_LIGHT);
        g.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, PANEL);
    }

    /** A sunken box like an inventory slot. */
    protected static void slot(GuiGraphics g, int x1, int y1, int x2, int y2, int fill) {
        g.fill(x1, y1, x2, y2, PANEL_LIGHT);
        g.fill(x1, y1, x2 - 1, y2 - 1, SLOT_DARK);
        g.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, fill);
    }

    protected void text(GuiGraphics g, String text, float x, float y, float size, int color, boolean shadow) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size, size);
        g.drawString(this.font, text, 0, 0, color, shadow);
        g.pose().popMatrix();
    }

    protected void centered(GuiGraphics g, String text, float centerX, float y, float size, int color, boolean shadow) {
        text(g, text, centerX - this.font.width(text) * size / 2.0f, y, size, color, shadow);
    }

    protected void rightAligned(GuiGraphics g, String text, float rightX, float y, float size, int color) {
        text(g, text, rightX - this.font.width(text) * size, y, size, color, false);
    }

    protected Font font() {
        return this.font;
    }

    protected static void image(GuiGraphics g, ResourceLocation texture, float x, float y, int width, int texW, int texH) {
        float s = width / (float) texW;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        g.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0f, 0.0f, texW, texH, texW, texH);
        g.pose().popMatrix();
    }

    // ── Screen ───────────────────────────────────────────────────────────────

    private void hideHud() {
        if (hudHiddenBefore == null && this.minecraft != null) {
            hudHiddenBefore = this.minecraft.options.hideGui;
            this.minecraft.options.hideGui = true;
        }
    }

    @Override
    public void removed() {
        super.removed();
        if (hudHiddenBefore != null && this.minecraft != null) {
            this.minecraft.options.hideGui = hudHiddenBefore;
            hudHiddenBefore = null;
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    static Minecraft mc() {
        return Minecraft.getInstance();
    }
}
