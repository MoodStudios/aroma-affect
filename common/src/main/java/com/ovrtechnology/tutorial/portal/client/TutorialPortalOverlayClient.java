package com.ovrtechnology.tutorial.portal.client;

import com.ovrtechnology.AromaAffect;
import dev.architectury.event.events.client.ClientGuiEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Client-side renderer for the tutorial portal overlay.
 * <p>
 * Renders a purple pulsing overlay on the screen when the player
 * is inside a tutorial portal area, building up before teleportation.
 */
public final class TutorialPortalOverlayClient {

    private static float currentProgress = 0.0f;
    private static float displayProgress = 0.0f;
    private static final float LERP_SPEED = 0.25f;

    private static boolean initialized = false;

    /**
     * Solid cover over the purple one. The purple overlay lets the world show through, so after
     * START the player saw the room they wait in during the intro before being sent away. The cover
     * goes up the moment START is pressed and fades once the server starts fading its overlay out.
     */
    private static boolean coverRequested = false;
    private static float coverAlpha = 0.0f;
    private static int coverTicks = 0;
    private static final int COVER_MAX_TICKS = 100;
    private static final int COVER_COLOR = 0x2A0A3D;

    private TutorialPortalOverlayClient() {
    }

    /**
     * Initializes the portal overlay renderer.
     */
    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        // Register tick handler for smooth interpolation
        ClientTickEvent.CLIENT_POST.register(client -> {
            // Smoothly interpolate towards target progress
            if (Math.abs(displayProgress - currentProgress) > 0.001f) {
                displayProgress += (currentProgress - displayProgress) * LERP_SPEED;
            } else {
                displayProgress = currentProgress;
            }
            if (coverRequested && ++coverTicks > COVER_MAX_TICKS) {
                // The server never answered: don't leave the screen covered
                coverRequested = false;
            }
            if (!coverRequested && coverAlpha > 0.0f) {
                coverAlpha = Math.max(0.0f, coverAlpha - 0.08f);
            }
        });

        // Register HUD overlay renderer
        ClientGuiEvent.RENDER_HUD.register((graphics, tickDelta) -> {
            if (displayProgress > 0.001f) {
                renderPortalOverlay(graphics, displayProgress);
            }
            if (coverAlpha > 0.0f) {
                int alpha = (int) (coverAlpha * 255) & 0xFF;
                graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (alpha << 24) | COVER_COLOR);
            }
        });

        AromaAffect.LOGGER.debug("Tutorial portal overlay client initialized");
    }

    /**
     * Sets the portal overlay progress.
     * Called from networking when server sends portal state.
     *
     * @param progress 0.0 = no overlay, 1.0 = full overlay
     */
    public static void setProgress(float progress) {
        float next = Math.max(0.0f, Math.min(1.0f, progress));
        if (coverRequested && next < currentProgress && currentProgress >= 1.0f) {
            // The player has been moved and the fade out begins: lift the cover with it
            coverRequested = false;
        }
        currentProgress = next;
    }

    /** Covers the screen right away, until the server's teleport fade starts lifting. */
    public static void cover() {
        coverRequested = true;
        coverTicks = 0;
        coverAlpha = 1.0f;
    }

    /**
     * Clears the portal overlay immediately.
     */
    public static void clear() {
        currentProgress = 0.0f;
        displayProgress = 0.0f;
        coverRequested = false;
        coverAlpha = 0.0f;
    }

    /**
     * Renders the portal overlay effect - purple vignette that intensifies.
     */
    private static void renderPortalOverlay(GuiGraphics graphics, float progress) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }

        int screenWidth = minecraft.getWindow().getGuiScaledWidth();
        int screenHeight = minecraft.getWindow().getGuiScaledHeight();

        // Pulsing effect
        long time = System.currentTimeMillis();
        float pulse = (float) (Math.sin(time / 150.0) * 0.1 + 0.9);

        // Alpha increases with progress, with pulse
        int alpha = (int) (progress * pulse * 180) & 0xFF;

        // Purple color (0x8B00FF) with calculated alpha
        int color = (alpha << 24) | 0x6B00AA;

        // Fill screen with purple overlay
        graphics.fill(0, 0, screenWidth, screenHeight, color);
    }
}
