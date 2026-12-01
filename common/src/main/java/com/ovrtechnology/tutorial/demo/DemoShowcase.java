package com.ovrtechnology.tutorial.demo;

import com.ovrtechnology.AromaAffect;
import com.ovrtechnology.network.TutorialScentCounterNetworking;
import com.ovrtechnology.tutorial.demo.client.DemoAreaHintHud;
import com.ovrtechnology.tutorial.oliver.TutorialOliverEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * A walk through the walkaround played like a visitor would, for screen recordings of a build
 * ({@code AROMAAFFECT_DEMO_SHOWCASE=1} with the autopilot). {@link DemoPilot} walks with the
 * movement keys and right clicks with the crosshair, so the hints show as they would for anyone:
 * the guide, the cake and the stove, the beef chest and the campfire, the cat, the apples and a horse.
 * Logs what happens and closes the game at the end.
 */
final class DemoShowcase {

    private static final String TAG = "[showcase] ";
    /** Ticks the start screen stays up first, so the video shows Start under the video's titles. */
    static final int START_AT_TICK = 440;

    private static final BlockPos CAKE = DemoWalkaroundGuide.CAKE_POS;
    private static final BlockPos STOVE = DemoWalkaroundGuide.STOVE_POS;
    private static final BlockPos BEEF_CHEST = new BlockPos(9, 21, -243);
    private static final BlockPos CAMPFIRE = new BlockPos(5, 20, -238);
    private static final BlockPos APPLE_CHEST = new BlockPos(76, 20, -233);
    private static final Vec3 CAT_HOUSE = new Vec3(44, 20, -223);
    private static final Vec3 STABLE = new Vec3(77, 20, -236);

    /** One part of the walk; ticked until it says it is done. */
    private interface Step {
        boolean tick(Minecraft mc, int t);
    }

    private static final DemoPilot pilot = new DemoPilot();
    private static List<Step> steps;
    private static int current = 0;
    private static int stepTicks = 0;

    private DemoShowcase() {
    }

    static boolean enabled() {
        String value = System.getenv("AROMAAFFECT_DEMO_SHOWCASE");
        return value != null && !value.isBlank() && !value.equals("0");
    }

    /** @return true once the walk is over */
    static boolean tick(Minecraft mc, int ticks) {
        if (mc.player == null || mc.level == null) return false;
        if (steps == null) steps = script();
        if (current >= steps.size()) {
            DemoPilot.release();
            AromaAffect.LOGGER.info(TAG + "DONE");
            return true;
        }
        if (steps.get(current).tick(mc, stepTicks++)) {
            current++;
            stepTicks = 0;
        }
        return false;
    }

    private static List<Step> script() {
        List<Step> s = new ArrayList<>();
        // The guide's welcome, read and closed
        s.add(waitForDialogue(110));
        s.add(lookAround());
        // Ask the guide for a hint
        s.add(walk(() -> aim(guide()), 3.0));
        s.add(clickOn(() -> aim(guide()), 30, "guide"));
        s.add(waitForDialogue(90));
        // Kitchen: the cake, then the stove
        s.add(walk(() -> Vec3.atCenterOf(CAKE), 3.2));
        s.add(clickOn(() -> Vec3.atCenterOf(CAKE), 35, "cake"));
        s.add(pause(25));
        s.add(walk(() -> Vec3.atCenterOf(STOVE), 3.2));
        s.add(clickOn(() -> Vec3.atCenterOf(STOVE), 35, "stove"));
        s.add(pause(30));
        // Beef from the chest, cooked on the campfire outside
        s.add(walk(() -> Vec3.atCenterOf(BEEF_CHEST), 3.2));
        s.add(clickOn(() -> Vec3.atCenterOf(BEEF_CHEST), 35, "beef chest"));
        s.add(takeFromChest(Items.BEEF));
        s.add(walk(() -> Vec3.atCenterOf(CAMPFIRE), 3.2));
        s.add(clickOn(() -> Vec3.atCenterOf(CAMPFIRE).add(0, -0.1, 0), 35, "campfire"));
        s.add(pause(40));
        // The cat in the little house
        s.add(walk(() -> aim(cat()), 2.8));
        s.add(clickOn(() -> aim(cat()), 30, "cat"));
        s.add(pause(30));
        // Apples from the chest by the stable, for a horse
        s.add(walk(() -> Vec3.atCenterOf(APPLE_CHEST), 3.2));
        s.add(clickOn(() -> Vec3.atCenterOf(APPLE_CHEST), 35, "apple chest"));
        s.add(takeFromChest(Items.APPLE));
        s.add(walk(() -> aim(horse()), 2.8));
        s.add(clickOn(() -> aim(horse()), 30, "horse"));
        s.add(pause(60));
        return s;
    }

    // ── Steps ────────────────────────────────────────────────────────────────

    private static Step pause(int ticks) {
        return (mc, t) -> t >= ticks;
    }

    /** Waits for the guide's dialogue box, leaves it up long enough to read, then closes it. */
    private static Step waitForDialogue(int readTicks) {
        int[] openedAt = {-1};
        return (mc, t) -> {
            boolean open = mc.screen instanceof com.ovrtechnology.tutorial.oliver.client.dialogue.TutorialOliverDialogueScreen;
            if (open && openedAt[0] < 0) openedAt[0] = t;
            if (openedAt[0] >= 0 && t - openedAt[0] >= readTicks) {
                if (open) mc.setScreen(null);
                openedAt[0] = -1;
                return true;
            }
            return openedAt[0] < 0 && t > 200;
        };
    }

    /** A slow look to the left and back, as people do when they arrive somewhere new. */
    private static Step lookAround() {
        float[] start = {0};
        return (mc, t) -> {
            if (t == 0) start[0] = mc.player.getYRot();
            float target = t < 35 ? start[0] - 70.0f : start[0] + 10.0f;
            float delta = target - mc.player.getYRot();
            mc.player.setYRot(mc.player.getYRot() + Math.max(-4.0f, Math.min(4.0f, delta * 0.12f)));
            mc.player.setYHeadRot(mc.player.getYRot());
            return t >= 75;
        };
    }

    private static Step walk(Supplier<Vec3> target, double reach) {
        return (mc, t) -> {
            if (t == 0) pilot.walkTo(target, reach);
            boolean there = pilot.tickWalk();
            if (t > 20 * 40) {
                AromaAffect.LOGGER.warn(TAG + "gave up walking to {}", target.get());
                DemoPilot.release();
                return true;
            }
            return there;
        };
    }

    /**
     * Turns to the target, leaves the hint under the crosshair up for {@code showTicks}, then right
     * clicks. Logs the hint that was showing and the scents before and after.
     */
    private static Step clickOn(Supplier<Vec3> target, int showTicks, String what) {
        int[] aimedAt = {-1};
        return (mc, t) -> {
            boolean aimed = DemoPilot.aimAt(target.get(), 9.0f);
            if (aimedAt[0] < 0 && (aimed || t > 40)) {
                aimedAt[0] = t;
                AromaAffect.LOGGER.info(TAG + "{}: crosshair on {}, hint='{}'", what, describe(mc.hitResult),
                        DemoAreaHintHud.currentHint().text());
            }
            if (aimedAt[0] >= 0 && t - aimedAt[0] >= showTicks) {
                HitResult hit = DemoPilot.rightClick();
                AromaAffect.LOGGER.info(TAG + "{}: right clicked {}, scents={} {}", what, describe(hit),
                        TutorialScentCounterNetworking.getClientDetectedCount(),
                        TutorialScentCounterNetworking.getClientDetectedScents());
                aimedAt[0] = -1;
                return true;
            }
            return false;
        };
    }

    /** In an open chest: shift clicks the first stack of the item, closes it and holds the item. */
    private static Step takeFromChest(Item item) {
        return (mc, t) -> {
            if (!(mc.screen instanceof AbstractContainerScreen<?>)) {
                if (t > 60) {
                    AromaAffect.LOGGER.warn(TAG + "the chest did not open");
                    return true;
                }
                return false;
            }
            AbstractContainerMenu menu = mc.player.containerMenu;
            if (t == 30) {
                for (Slot slot : menu.slots) {
                    if (slot.container != mc.player.getInventory() && slot.getItem().is(item)) {
                        mc.gameMode.handleInventoryMouseClick(menu.containerId, slot.index, 0, ClickType.QUICK_MOVE, mc.player);
                        break;
                    }
                }
            }
            if (t == 55) {
                mc.player.closeContainer();
                for (int i = 0; i < 9; i++) {
                    if (mc.player.getInventory().getItem(i).is(item)) {
                        mc.player.getInventory().setSelectedSlot(i);
                        break;
                    }
                }
                AromaAffect.LOGGER.info(TAG + "took {}, holding {}", item, mc.player.getMainHandItem());
                return true;
            }
            return false;
        };
    }

    // ── Targets ──────────────────────────────────────────────────────────────

    private static Vec3 aim(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        return entity == null ? mc.player.getEyePosition() : DemoPilot.aimPoint(entity);
    }

    private static Entity guide() {
        Minecraft mc = Minecraft.getInstance();
        return nearest(mc.level.getEntitiesOfClass(TutorialOliverEntity.class, mc.player.getBoundingBox().inflate(32)),
                mc.player.position());
    }

    private static Entity cat() {
        Minecraft mc = Minecraft.getInstance();
        return nearest(mc.level.getEntitiesOfClass(Cat.class, new AABB(CAT_HOUSE, CAT_HOUSE).inflate(24)), CAT_HOUSE);
    }

    private static Entity horse() {
        Minecraft mc = Minecraft.getInstance();
        Vec3 from = mc.player.position().distanceTo(STABLE) < 20 ? mc.player.position() : STABLE;
        return nearest(mc.level.getEntitiesOfClass(AbstractHorse.class, new AABB(STABLE, STABLE).inflate(20)), from);
    }

    private static Entity nearest(List<? extends Entity> entities, Vec3 from) {
        return entities.stream().min(Comparator.comparingDouble(e -> e.position().distanceTo(from))).orElse(null);
    }

    private static String describe(HitResult hit) {
        if (hit instanceof EntityHitResult e) return e.getEntity().getType().toShortString();
        if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK) {
            return Minecraft.getInstance().level.getBlockState(b.getBlockPos()).getBlock() + " " + b.getBlockPos().toShortString();
        }
        return "nothing";
    }
}
