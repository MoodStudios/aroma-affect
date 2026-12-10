package com.ovrtechnology.tutorial.demo.client;

import com.ovrtechnology.network.TutorialScentCounterNetworking;
import com.ovrtechnology.tutorial.demo.DemoWalkaroundGuide;
import com.ovrtechnology.tutorial.oliver.TutorialOliverEntity;
import dev.architectury.event.events.client.ClientGuiEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The walkaround's hints under the crosshair: a mouse icon and "Right Click to ..." for what the
 * player is looking at, while that thing still has a scent to give. Looking at the beef chest says
 * "Right Click to take beef", looking at a campfire with the beef in hand "Right Click to cook beef".
 */
public final class DemoAreaHintHud {

    private static final float FADE_SPEED = 0.15f;
    private static final int YELLOW = 0xFFFF00;
    private static final int ICON_W = 8;
    private static final int ICON_H = 11;

    private static final Set<Item> RAW_MEAT = Set.of(Items.BEEF, Items.PORKCHOP, Items.CHICKEN, Items.MUTTON);
    private static final Map<String, Item> CHEST_ITEM = Map.of(
            "beef", Items.BEEF, "apple", Items.APPLE, "flint", Items.FLINT_AND_STEEL, "honey", Items.HONEY_BOTTLE);
    private static final Map<String, String> CHEST_SCENT = Map.of(
            "beef", "Smoky", "apple", "Barnyard", "flint", "Smoky", "honey", "Sweet");
    private static final Map<String, String> CHEST_TEXT = Map.of(
            "beef", "Right Click to take beef", "apple", "Right Click to take apples",
            "flint", "Right Click to take flint & steel", "honey", "Right Click to take honey");

    /** A hint: the words and whether the mouse icon goes in front. */
    public record Hint(String text, boolean mouse) {
        static final Hint NONE = new Hint("", false);
    }

    private static boolean initialized = false;
    private static float opacity = 0.0f;
    private static Hint shown = Hint.NONE;

    private DemoAreaHintHud() {
    }

    public static void init() {
        if (initialized) return;
        initialized = true;
        ClientGuiEvent.RENDER_HUD.register((graphics, tickCounter) -> render(graphics));
    }

    /** The hint for what the player is looking at and holding right now, or one with empty text. */
    public static Hint currentHint() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null || !DemoWalkaroundGuide.clientHintsOn()) return Hint.NONE;
        List<String> have = TutorialScentCounterNetworking.getClientDetectedScents();
        ItemStack held = player.getMainHandItem();
        HitResult hit = mc.hitResult;

        if (hit instanceof EntityHitResult entityHit) {
            Entity entity = entityHit.getEntity();
            if (entity instanceof TutorialOliverEntity) return new Hint("Right Click for a hint", true);
            if (entity instanceof AbstractHorse && !have.contains("Barnyard")) {
                return held.is(Items.APPLE) ? new Hint("Right Click to feed the horse", true)
                        : new Hint("Horses love apples", false);
            }
            if (entity instanceof net.minecraft.world.entity.animal.Cat && !have.contains("Kindred")) {
                return new Hint("Right Click to pet the cat", true);
            }
        }

        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = blockHit.getBlockPos();
            BlockState state = mc.level.getBlockState(pos);
            if (com.ovrtechnology.tutorial.demo.DemoAromaMatch.isStation(pos)) {
                return new Hint("Right Click to play Aroma Match", true);
            }
            if (pos.equals(DemoWalkaroundGuide.CAKE_POS) && state.is(Blocks.CAKE) && !have.contains("Sweet")) {
                return new Hint("Right Click to eat cake", true);
            }
            if (pos.equals(DemoWalkaroundGuide.STOVE_POS) && !have.contains("Savory Spice")) {
                return new Hint("Right Click to light the furnace", true);
            }
            String chest = DemoWalkaroundGuide.clientChestAt(pos);
            if (chest != null && !have.contains(CHEST_SCENT.get(chest)) && !carries(player, CHEST_ITEM.get(chest))) {
                return new Hint(CHEST_TEXT.get(chest), true);
            }
            if (!have.contains("Smoky")) {
                if (state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT)
                        && RAW_MEAT.contains(held.getItem())) {
                    return new Hint("Right Click to cook beef", true);
                }
                if (held.is(Items.FLINT_AND_STEEL) && pos.equals(DemoWalkaroundGuide.FLINT_CAMPFIRE)
                        && state.getBlock() instanceof CampfireBlock && !state.getValue(CampfireBlock.LIT)) {
                    return new Hint("Right Click to light the campfire", true);
                }
            }
        }

        if (held.is(Items.FLINT_AND_STEEL) && !have.contains("Smoky")) {
            // The flint & steel only works on the campfire next to its chest
            return new Hint("Light the campfire next to the chest", false);
        }

        if (held.is(Items.HONEY_BOTTLE) && !have.contains("Sweet")) {
            return new Hint("Hold Right Click to drink honey", true);
        }
        return Hint.NONE;
    }

    private static boolean carries(Player player, Item item) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(item)) return true;
        }
        return false;
    }

    private static void render(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        updateCampfireArrow(mc);
        renderFollowTrail(graphics, mc);
        Hint hint = currentHint();
        if (!hint.text().isEmpty()) shown = hint;
        opacity = hint.text().isEmpty() ? Math.max(0.0f, opacity - FADE_SPEED) : Math.min(1.0f, opacity + FADE_SPEED);
        if (opacity <= 0.02f || shown.text().isEmpty()) return;
        if (mc.player == null || mc.screen != null || mc.options.hideGui) return;

        int textW = mc.font.width(shown.text());
        int iconSpace = shown.mouse() ? ICON_W + 5 : 0;
        int width = iconSpace + textW;
        int x = (graphics.guiWidth() - width) / 2;
        int y = graphics.guiHeight() / 2 + 30;
        int alpha = (int) (opacity * 0xFF);
        graphics.fill(x - 6, y - 5, x + width + 6, y + 13, ((int) (opacity * 0xAA) << 24));
        if (shown.mouse()) drawMouse(graphics, x, y - 2, alpha);
        graphics.drawString(mc.font, shown.text(), x + iconSpace, y, (alpha << 24) | YELLOW, true);
    }

    /**
     * An arrow over the campfire by the flint & steel chest from when the player takes the flint &
     * steel until Smoky plays, so it is clear what to light.
     */
    private static void updateCampfireArrow(Minecraft mc) {
        boolean show = mc.player != null && mc.level != null && DemoWalkaroundGuide.clientHintsOn()
                && carries(mc.player, Items.FLINT_AND_STEEL)
                && !TutorialScentCounterNetworking.getClientDetectedScents().contains("Smoky");
        com.ovrtechnology.tutorial.waypoint.client.TutorialArrowHologram.setExtra("flint_campfire",
                show ? DemoWalkaroundGuide.FLINT_CAMPFIRE : null);
    }

    /** "Follow the trail" at the top of the screen while the trail leads to the open Omara room. */
    private static void renderFollowTrail(GuiGraphics graphics, Minecraft mc) {
        if (!com.ovrtechnology.tutorial.demo.DemoOmaraGate.clientFollowing()) return;
        if (mc.player == null || mc.screen != null || mc.options.hideGui) return;
        String text = "Follow the trail";
        float scale = 1.5f;
        int w = (int) (mc.font.width(text) * scale);
        int x = (graphics.guiWidth() - w) / 2;
        int y = 34;
        graphics.fill(x - 8, y - 5, x + w + 8, y + (int) (mc.font.lineHeight * scale) + 3, 0xAA000000);
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        graphics.drawString(mc.font, text, 0, 0, 0xFFE6CCFF, true);
        graphics.pose().popMatrix();
    }

    /** A small mouse with the right button lit, like the icons Jerry sent. */
    public static void drawMouse(GuiGraphics g, int x, int y, int alpha) {
        int white = (alpha << 24) | 0xFFFFFF;
        int yellow = (alpha << 24) | 0xFFC21A;
        int dark = (alpha << 24) | 0x1E1E1E;
        // Body
        g.fill(x + 1, y + 1, x + ICON_W - 1, y + ICON_H - 1, dark);
        // Right button
        g.fill(x + 4, y + 1, x + ICON_W - 1, y + 5, yellow);
        // Outline, corners left out so it reads round
        g.fill(x + 1, y, x + ICON_W - 1, y + 1, white);
        g.fill(x + 1, y + ICON_H - 1, x + ICON_W - 1, y + ICON_H, white);
        g.fill(x, y + 1, x + 1, y + ICON_H - 1, white);
        g.fill(x + ICON_W - 1, y + 1, x + ICON_W, y + ICON_H - 1, white);
        // Split between the buttons and under them
        g.fill(x + 3, y + 1, x + 4, y + 5, white);
        g.fill(x + 1, y + 5, x + ICON_W - 1, y + 6, white);
    }
}
