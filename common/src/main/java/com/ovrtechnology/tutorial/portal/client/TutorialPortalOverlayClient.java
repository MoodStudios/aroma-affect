package com.ovrtechnology.tutorial.portal.client;

import com.ovrtechnology.AromaAffect;
import dev.architectury.event.events.client.ClientTickEvent;
import net.minecraft.client.Minecraft;

/**
 * Client-side renderer for the tutorial portal overlay.
 * <p>
 * The tutorial portal's screen effect, built up before the teleport: the game's own nether portal
 * effect (the swirling portal texture over the screen and the warp), driven by the server's
 * progress instead of standing in a portal. Jerry asked for it in place of a purple screen.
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
    /** Whether the effect was on last tick, to play the portal sound as it starts. */
    private static boolean wasOn = false;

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
            applyPortalEffect(client);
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
     * Sets the player's nether portal effect, which the game draws and fades by itself: the portal
     * texture over the screen and the warp. Set after the player's own tick, which only lowers it.
     */
    private static void applyPortalEffect(Minecraft client) {
        if (client.player == null) {
            wasOn = false;
            return;
        }
        float target = Math.max(displayProgress, coverAlpha);
        boolean on = target > 0.001f;
        if (on && !wasOn) {
            client.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forLocalAmbience(
                    net.minecraft.sounds.SoundEvents.PORTAL_TRIGGER, client.player.getRandom().nextFloat() * 0.4f + 0.8f, 0.25f));
        }
        wasOn = on;
        if (on) {
            client.player.portalEffectIntensity = Math.max(client.player.portalEffectIntensity, Math.min(1.0f, target));
        }
    }
}
