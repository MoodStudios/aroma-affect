package com.ovrtechnology.tutorial.demo.client;

import com.ovrtechnology.tutorial.demo.DemoWalkaroundGuide;
import dev.architectury.event.events.client.ClientGuiEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The walkaround's area hints: what to press, in yellow under the crosshair, the same way the
 * tutorial says "Right Click to equip your Nose".
 */
public final class DemoAreaHintHud {

    private static final float FADE_SPEED = 0.15f;

    private static boolean initialized = false;
    private static float opacity = 0.0f;
    private static String shown = "";

    private DemoAreaHintHud() {
    }

    public static void init() {
        if (initialized) return;
        initialized = true;
        ClientGuiEvent.RENDER_HUD.register((graphics, tickCounter) -> render(graphics));
    }

    private static void render(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        String text = DemoWalkaroundGuide.getClientNote();
        if (!text.isEmpty()) shown = text;
        opacity = text.isEmpty() ? Math.max(0.0f, opacity - FADE_SPEED) : Math.min(1.0f, opacity + FADE_SPEED);
        if (opacity <= 0.02f || shown.isEmpty()) return;
        if (mc.player == null || mc.screen != null || mc.options.hideGui) return;

        int width = mc.font.width(shown);
        int x = (graphics.guiWidth() - width) / 2;
        int y = graphics.guiHeight() / 2 + 30;
        int alpha = (int) (opacity * 0xFF);
        graphics.fill(x - 6, y - 4, x + width + 6, y + 12, ((int) (opacity * 0xAA) << 24));
        graphics.drawString(mc.font, shown, x, y, (alpha << 24) | 0xFFFF00, true);
    }
}
