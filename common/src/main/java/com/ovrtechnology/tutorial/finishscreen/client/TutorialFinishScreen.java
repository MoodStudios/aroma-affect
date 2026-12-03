package com.ovrtechnology.tutorial.finishscreen.client;

import com.ovrtechnology.AromaAffect;
import com.ovrtechnology.tutorial.demo.DemoConfig;
import com.ovrtechnology.tutorial.demo.DemoWorldManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class TutorialFinishScreen extends Screen {

    // Main OVR logo (center) - 881x396 actual texture size
    private static final ResourceLocation OVR_LOGO =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "textures/gui/tutorial/ovr_logo.png");
    private static final int OVR_TEX_WIDTH = 881;
    private static final int OVR_TEX_HEIGHT = 396;
    private static final int OVR_DISPLAY_WIDTH = 190;

    // Mood Studios logo (top-right) - 735x289 actual texture size
    private static final ResourceLocation MOOD_LOGO =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "textures/gui/tutorial/moodlogo.png");
    private static final int MOOD_TEX_WIDTH = 735;
    private static final int MOOD_TEX_HEIGHT = 289;
    private static final int MOOD_DISPLAY_WIDTH = 50;

    // QR codes - 50x50 display size
    private static final ResourceLocation QR_LEFT =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "textures/gui/tutorial/qr_left.png");
    private static final ResourceLocation QR_RIGHT =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "textures/gui/tutorial/qr_right.png");
    private static final int QR_SIZE = 56;

    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 4;

    // Fade-in animation: 1.5 seconds = 30 ticks
    private static final int FADE_IN_TICKS = 30;

    // Animation state
    private int ticksOpen = 0;
    private Button keepPlayingButton;
    private Button omaraButton;
    private Button scentsButton;
    private boolean restartRequested = false;

    private static boolean timeExpired = false;

    public TutorialFinishScreen() {
        super(Component.literal("Thanks for Playing"));
    }

    /**
     * Sets whether the session is over: the time ran out or the player ended the demo.
     * When true the screen offers "Continue playing" (a new countdown in the same world) and, on a
     * demo station, a new game, which it starts by itself after {@link DemoConfig#finishScreenSeconds()}.
     */
    public static void setTimeExpired(boolean expired) {
        timeExpired = expired;
    }

    /** The end screen or one of the pages it opens (Omara Core 10, Explore the Scents). */
    public static boolean isEndScreen(net.minecraft.client.gui.screens.Screen screen) {
        return screen instanceof TutorialFinishScreen || screen instanceof OvrInfoScreen;
    }

    public static boolean isTimeExpired() {
        return timeExpired;
    }

    @Override
    protected void init() {
        super.init();
        hideHud();

        // Keep Playing, Explore Omara Core 10, Explore the Scents, as in Colin's mockup. When the
        // time ran out on a station, a new game starts by itself after finishScreenSeconds
        // (shown under the buttons) unless the visitor keeps playing.
        int w = Math.min(150, (this.width - 20 - BUTTON_GAP * 2) / 3);
        int x = (this.width - (w * 3 + BUTTON_GAP * 2)) / 2;
        int y = this.height - BUTTON_HEIGHT - (showsCountdown() ? 22 : 10);
        keepPlayingButton = Button.builder(Component.literal("Keep Playing"), btn -> keepPlaying())
                .bounds(x, y, w, BUTTON_HEIGHT).build();
        omaraButton = Button.builder(Component.literal("Explore Omara Core 10"),
                btn -> this.minecraft.setScreen(new OmaraCoreScreen(this))).bounds(x + w + BUTTON_GAP, y, w, BUTTON_HEIGHT).build();
        scentsButton = Button.builder(Component.literal("Explore the Scents"),
                btn -> this.minecraft.setScreen(new ExploreScentsScreen(this))).bounds(x + (w + BUTTON_GAP) * 2, y, w, BUTTON_HEIGHT).build();
        for (Button button : new Button[]{keepPlayingButton, omaraButton, scentsButton}) {
            button.active = ticksOpen >= FADE_IN_TICKS && !restartRequested;
            button.visible = ticksOpen >= FADE_IN_TICKS;
            addRenderableWidget(button);
        }
    }

    /** On a station whose time ran out the screen starts the next game by itself. */
    private boolean showsCountdown() {
        return timeExpired && DemoWorldManager.isStationSession();
    }

    @Override
    public void tick() {
        super.tick();
        ticksOpen++;
        if (ticksOpen >= FADE_IN_TICKS) {
            for (Button button : new Button[]{keepPlayingButton, omaraButton, scentsButton}) {
                if (button == null) continue;
                button.active = !restartRequested;
                button.visible = true;
            }
        }
        if (showsCountdown() && secondsUntilRestart() <= 0) {
            requestRestart();
        }
    }

    /** Back to the game: a new countdown when the time ran out, otherwise just close. */
    public void keepPlaying() {
        if (restartRequested) return;
        if (timeExpired) {
            requestKeepPlaying();
        } else if (this.minecraft != null) {
            this.minecraft.setScreen(null);
        }
    }

    private int secondsUntilRestart() {
        return DemoConfig.get().finishScreenSeconds() - ticksOpen / 20;
    }

    private void requestRestart() {
        if (restartRequested) return;
        restartRequested = true;
        for (Button button : new Button[]{keepPlayingButton, omaraButton, scentsButton}) {
            if (button != null) button.active = false;
        }
        DemoWorldManager.restartSession();
    }

    /** Back into the same world; the server starts a new countdown. */
    private void requestKeepPlaying() {
        if (restartRequested) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            com.ovrtechnology.network.TutorialFinishNetworking.sendContinueToServer(mc.player.registryAccess());
        }
        timeExpired = false;
        super.onClose();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Calculate fade progress (0.0 to 1.0) with smoothstep
        float fadeProgress = Math.min(1.0f, (ticksOpen + partialTick) / FADE_IN_TICKS);
        float alpha = fadeProgress * fadeProgress * (3.0f - 2.0f * fadeProgress);

        // During fade-in: start fully black (0xFF) and transition to target overlay (0xAA)
        int overlayAlpha;
        if (alpha < 1.0f) {
            overlayAlpha = (int) (0xFF - (0xFF - 0xAA) * alpha) & 0xFF;
        } else {
            overlayAlpha = 0xAA;
        }
        int overlayColor = (overlayAlpha << 24);
        graphics.fill(-100, -100, this.width + 100, this.height + 100, overlayColor);

        // Don't render content until fade has started enough
        if (alpha < 0.05f) return;

        // "Powered by" text + Mood Studios logo (top-right corner)
        float moodScale = (float) MOOD_DISPLAY_WIDTH / MOOD_TEX_WIDTH;
        int moodDisplayHeight = (int) (MOOD_TEX_HEIGHT * moodScale);
        int moodX = this.width - MOOD_DISPLAY_WIDTH - 10;

        // "Powered by" text above Mood logo (smaller font using scale)
        String poweredByText = "Powered by";
        float textScale = 0.7f;
        int textWidth = (int) (Minecraft.getInstance().font.width(poweredByText) * textScale);
        int textX = moodX + (MOOD_DISPLAY_WIDTH - textWidth) / 2;
        graphics.pose().pushMatrix();
        graphics.pose().translate(textX, 10);
        graphics.pose().scale(textScale, textScale);
        graphics.drawString(Minecraft.getInstance().font, poweredByText, 0, 0, 0xFFFFFFFF, false);
        graphics.pose().popMatrix();

        // Mood Studios logo below text
        graphics.pose().pushMatrix();
        graphics.pose().translate(moodX, 22);
        graphics.pose().scale(moodScale, moodScale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, MOOD_LOGO,
                0, 0, 0.0f, 0.0f,
                MOOD_TEX_WIDTH, MOOD_TEX_HEIGHT, MOOD_TEX_WIDTH, MOOD_TEX_HEIGHT);
        graphics.pose().popMatrix();

        // Calculate total content height to center vertically
        float ovrScale = (float) OVR_DISPLAY_WIDTH / OVR_TEX_WIDTH;
        int ovrDisplayHeight = (int) (OVR_TEX_HEIGHT * ovrScale);
        int gap = 8;
        int labelHeight = 12;
        int totalContentHeight = ovrDisplayHeight + gap + labelHeight + QR_SIZE + gap + BUTTON_HEIGHT;
        int startY = (this.height - totalContentHeight) / 2;

        // Main OVR logo (center) - scaled
        int logoX = (this.width - OVR_DISPLAY_WIDTH) / 2;
        int logoY = startY;
        graphics.pose().pushMatrix();
        graphics.pose().translate(logoX, logoY);
        graphics.pose().scale(ovrScale, ovrScale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, OVR_LOGO,
                0, 0, 0.0f, 0.0f,
                OVR_TEX_WIDTH, OVR_TEX_HEIGHT, OVR_TEX_WIDTH, OVR_TEX_HEIGHT);
        graphics.pose().popMatrix();

        // Single QR code centered below OVR logo
        int qrLabelY = logoY + ovrDisplayHeight + gap;
        int qrY = qrLabelY + labelHeight;
        int qrX = (this.width - QR_SIZE) / 2;

        String qrLabel = "ovrtechnology.com/aroma-affect";
        int qrLabelWidth = Minecraft.getInstance().font.width(qrLabel);
        int qrLabelX = (this.width - qrLabelWidth) / 2;
        graphics.drawString(Minecraft.getInstance().font, qrLabel, qrLabelX, qrLabelY, 0xFFFFFFFF, false);
        graphics.blit(RenderPipelines.GUI_TEXTURED, QR_LEFT,
                qrX, qrY, 0.0f, 0.0f,
                QR_SIZE, QR_SIZE, QR_SIZE, QR_SIZE);

        // "Thanks for playing" text above the button
        String thanksText = "Thanks for playing";
        int thanksTextWidth = Minecraft.getInstance().font.width(thanksText);
        int thanksTextX = (this.width - thanksTextWidth) / 2;
        int buttonsY = this.height - BUTTON_HEIGHT - (showsCountdown() ? 22 : 10);
        int thanksTextY = buttonsY - 12;
        graphics.drawString(Minecraft.getInstance().font, thanksText, thanksTextX, thanksTextY, 0xFFFFFFFF, true);
        if (showsCountdown() && ticksOpen >= FADE_IN_TICKS) {
            String next = restartRequested ? "Starting a new game..."
                    : "A new game starts in " + Math.max(0, secondsUntilRestart()) + "s";
            int nextW = Minecraft.getInstance().font.width(next);
            graphics.drawString(Minecraft.getInstance().font, next, (this.width - nextW) / 2,
                    this.height - 16, 0xFFAAAAAA, false);
        }
    }

    /** hideGui as it was before this screen hid the HUD, to put back when it closes. */
    private Boolean hudHiddenBefore = null;

    private void hideHud() {
        // The HUD would show through: hearts under "Thanks for playing" and a scent mask
        // (Machina's dark purple edge looks like the player is dying)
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
        if (timeExpired || restartRequested) {
            return;
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }
}
