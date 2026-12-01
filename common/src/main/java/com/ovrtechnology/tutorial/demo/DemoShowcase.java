package com.ovrtechnology.tutorial.demo;

import com.ovrtechnology.AromaAffect;
import com.ovrtechnology.network.TutorialScentCounterNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * A walk through the walkaround at a watchable pace, for screen recordings of a build
 * ({@code AROMAAFFECT_DEMO_SHOWCASE=1} with the autopilot): the guide's welcome and a hint, the
 * kitchen, the bedroom upstairs, the campfire, the barn and the stable. Logs what happens and
 * closes the game at the end.
 */
final class DemoShowcase {

    private static final String TAG = "[showcase] ";
    /** Ticks the start screen stays up first, so the video shows the logo moving to the corner. */
    static final int START_AT_TICK = 440;

    private static final BlockPos CAKE = new BlockPos(22, 22, -239);
    private static final BlockPos STOVE = new BlockPos(18, 22, -243);
    private static final BlockPos CAMPFIRE = new BlockPos(5, 20, -238);

    private DemoShowcase() {
    }

    static boolean enabled() {
        String value = System.getenv("AROMAAFFECT_DEMO_SHOWCASE");
        return value != null && !value.isBlank() && !value.equals("0");
    }

    /** @return true once the walk is over */
    static boolean tick(Minecraft mc, int ticks) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return false;

        switch (ticks) {
            case 330, 470 -> {
                log(mc, "closing the dialogue");
                mc.setScreen(null);
            }
            case 340 -> DemoWalkaroundCheck.onServer(server, player -> {
                List<Villager> guides = DemoWalkaroundCheck.guides(DemoWalkaroundCheck.level(player));
                if (!guides.isEmpty()) {
                    player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                            guides.get(0).getEyePosition());
                    player.interactOn(guides.get(0), InteractionHand.MAIN_HAND);
                }
            });
            case 480 -> teleport(server, 25, -239, 21, 90.0F, 25.0F);
            case 530 -> log(mc, "kitchen");
            case 540 -> use(server, CAKE, Direction.EAST);
            case 580 -> log(mc, "after the cake");
            case 600 -> use(server, STOVE, Direction.EAST);
            case 640 -> log(mc, "after the stove");
            // Upstairs bedroom, where the old tutorial ended
            case 670 -> teleport(server, 30, -244, 24, 180.0F, 10.0F);
            case 780 -> log(mc, "bedroom, finish screen open: "
                    + (mc.screen instanceof com.ovrtechnology.tutorial.finishscreen.client.TutorialFinishScreen));
            case 800 -> {
                teleport(server, 7, -236, 20, 121.0F, 40.0F);
                DemoWalkaroundCheck.onServer(server, player ->
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF, 3)));
            }
            case 850 -> log(mc, "campfire");
            case 860 -> use(server, CAMPFIRE, Direction.UP);
            case 920 -> log(mc, "after the campfire");
            // The barn next to the stable: no hint here
            case 940 -> teleport(server, 76, -247, 20, 0.0F, 10.0F);
            case 1000 -> log(mc, "barn");
            case 1020 -> teleport(server, 77, -236, 20, -90.0F, 15.0F);
            case 1070 -> log(mc, "stable");
            case 1080 -> DemoWalkaroundCheck.onServer(server, player -> {
                List<Horse> horses = DemoWalkaroundCheck.level(player)
                        .getEntitiesOfClass(Horse.class, player.getBoundingBox().inflate(12));
                if (!horses.isEmpty()) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 3));
                    player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                            horses.get(0).getEyePosition());
                    player.interactOn(horses.get(0), InteractionHand.MAIN_HAND);
                }
            });
            case 1140 -> log(mc, "after the horse");
            case 1180 -> {
                AromaAffect.LOGGER.info(TAG + "DONE");
                return true;
            }
            default -> {
            }
        }
        return false;
    }

    private static void teleport(MinecraftServer server, int x, int z, int fromY, float yaw, float pitch) {
        DemoWalkaroundCheck.onServer(server, player -> {
            ServerLevel level = DemoWalkaroundCheck.level(player);
            int y = DemoWalkaroundCheck.standingY(level, x, z, fromY);
            player.teleportTo(level, x + 0.5, y, z + 0.5, Set.of(), yaw, pitch, false);
        });
    }

    private static void use(MinecraftServer server, BlockPos pos, Direction face) {
        DemoWalkaroundCheck.onServer(server, player -> {
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(pos));
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
            player.gameMode.useItemOn(player, DemoWalkaroundCheck.level(player), player.getMainHandItem(),
                    InteractionHand.MAIN_HAND, hit);
            player.swing(InteractionHand.MAIN_HAND, true);
        });
    }

    private static void log(Minecraft mc, String where) {
        AromaAffect.LOGGER.info(TAG + "{}: hint='{}' scents={} {}", where, com.ovrtechnology.tutorial.demo.client.DemoAreaHintHud.currentHint().text(),
                TutorialScentCounterNetworking.getClientDetectedCount(),
                TutorialScentCounterNetworking.getClientDetectedScents());
    }
}
