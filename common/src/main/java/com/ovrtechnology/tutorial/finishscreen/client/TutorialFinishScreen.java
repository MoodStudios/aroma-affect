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
     * When true a demo station offers "Start New Demo", and starts it by itself after
     * {@link DemoConfig#finishScreenSeconds()}. Elsewhere the screen offers a new countdown in the same world.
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

        // Start New Demo (Keep Playing off a station), Explore Omara Core 10, Explore the Scents, as in
        // Colin's mockup. On a station a new game starts by itself after finishScreenSeconds, counted
        // down in the middle of the screen. A new countdown in the same world would let a visitor
        // keep the station forever, so a station only offers a new demo.
        int w = Math.min(150, (this.width - 20 - BUTTON_GAP * 2) / 3);
        int x = (this.width - (w * 3 + BUTTON_GAP * 2)) / 2;
        int y = this.height - BUTTON_HEIGHT - 10;
        keepPlayingButton = Button.builder(Component.literal(primaryLabel()), btn -> keepPlaying())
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

    /** Label of the first button, here and on the pages it opens. */
    public static String primaryLabel() {
        return offersNewDemo() ? "Start New Demo" : "Keep Playing";
    }

    /** A station whose session is over only offers a new demo, in a fresh world. */
    private static boolean offersNewDemo() {
        return timeExpired && DemoWorldManager.isStationSession();
    }

    /**
     * The first button: a new demo on a station whose session is over, a new countdown in the same
     * world when the time ran out elsewhere, otherwise just back to the game.
     */
    public void keepPlaying() {
        if (restartRequested) return;
        if (offersNewDemo()) {
            // From the Omara or scents page: back here, where "Starting a new game..." shows
            if (this.minecraft != null && this.minecraft.screen != this) this.minecraft.setScreen(this);
            requestRestart();
        } else if (timeExpired) {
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

        // OVR logo in the middle, the countdown to the next game under it
        float ovrScale = (float) OVR_DISPLAY_WIDTH / OVR_TEX_WIDTH;
        int ovrDisplayHeight = (int) (OVR_TEX_HEIGHT * ovrScale);
        boolean countdown = showsCountdown() && ticksOpen >= FADE_IN_TICKS;
        float countScale = 1.5f;
        int countHeight = (int) (Minecraft.getInstance().font.lineHeight * countScale);
        int gap = 14;
        int totalContentHeight = ovrDisplayHeight + gap + countHeight;
        int buttonsY = this.height - BUTTON_HEIGHT - 10;
        int startY = Math.max(10, (buttonsY - 16 - totalContentHeight) / 2);

        int logoX = (this.width - OVR_DISPLAY_WIDTH) / 2;
        int logoY = startY;
        graphics.pose().pushMatrix();
        graphics.pose().translate(logoX, logoY);
        graphics.pose().scale(ovrScale, ovrScale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, OVR_LOGO,
                0, 0, 0.0f, 0.0f,
                OVR_TEX_WIDTH, OVR_TEX_HEIGHT, OVR_TEX_WIDTH, OVR_TEX_HEIGHT);
        graphics.pose().popMatrix();

        if (countdown) {
            String next = restartRequested ? "Starting a new game..."
                    : "A new game starts in " + Math.max(0, secondsUntilRestart()) + "s";
            int nextW = Minecraft.getInstance().font.width(next);
            graphics.pose().pushMatrix();
            graphics.pose().translate((this.width - nextW * countScale) / 2.0f, logoY + ovrDisplayHeight + gap);
            graphics.pose().scale(countScale, countScale);
            graphics.drawString(Minecraft.getInstance().font, next, 0, 0, 0xFFFFFFFF, true);
            graphics.pose().popMatrix();
        }

        // "Thanks for playing" above the buttons
        String thanksText = "Thanks for playing";
        int thanksTextWidth = Minecraft.getInstance().font.width(thanksText);
        graphics.drawString(Minecraft.getInstance().font, thanksText, (this.width - thanksTextWidth) / 2,
                buttonsY - 12, 0xFFFFFFFF, true);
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
