package com.ovrtechnology.tutorial.demo;

import com.ovrtechnology.AromaAffect;
import com.ovrtechnology.tutorial.TutorialModule;
import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.BlockEvent;
import dev.architectury.event.events.common.InteractionEvent;
import dev.architectury.networking.NetworkManager;
import io.netty.buffer.Unpooled;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * Aroma Match in the Omara room: a button on the wall by the entrance, under a sign, opens a memory game
 * played by smell alone (the screen is {@code AromaMatchScreen}). The map isn't changed: the button and
 * the sign are put in with the room's wall, each new game.
 */
public final class DemoAromaMatch {

    private static final ResourceLocation OPEN_PACKET =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "demo_match_open");

    /** On the room's south wall, left of the entrance, at eye height. */
    public static final BlockPos BUTTON = new BlockPos(-20, 22, -263);
    public static final BlockPos SIGN = BUTTON.above();
    /** The wall block the button sits on, made amethyst so it stands out from the logs. */
    public static final BlockPos BACK = BUTTON.south();

    private static boolean initialized = false;

    private DemoAromaMatch() {
    }

    public static void init() {
        if (initialized) return;
        initialized = true;

        NetworkManager.registerReceiver(NetworkManager.Side.S2C, OPEN_PACKET, (buf, context) ->
                context.queue(DemoAromaMatch::openOnClient));

        InteractionEvent.RIGHT_CLICK_BLOCK.register((player, hand, pos, direction) -> {
            if (!isStation(pos)) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer serverPlayer) || hand != InteractionHand.MAIN_HAND) {
                return InteractionResult.PASS;
            }
            if (!(serverPlayer.level() instanceof ServerLevel level) || !TutorialModule.isActive(level)) {
                return InteractionResult.PASS;
            }
            AromaAffect.LOGGER.info("[match] {} pressed the Aroma Match button", serverPlayer.getName().getString());
            NetworkManager.sendToPlayer(serverPlayer, OPEN_PACKET,
                    new RegistryFriendlyByteBuf(Unpooled.buffer(), serverPlayer.registryAccess()));
            // The button itself still clicks and goes in
            return pos.equals(BUTTON) ? InteractionResult.PASS : InteractionResult.SUCCESS;
        });

        BlockEvent.BREAK.register((level, pos, state, player, xp) ->
                isStation(pos) && level instanceof ServerLevel server && TutorialModule.isActive(server) ? EventResult.interruptFalse() : EventResult.pass());
    }

    /** The button, its sign and the block behind it: any of them starts the game. */
    public static boolean isStation(BlockPos pos) {
        return pos.equals(BUTTON) || pos.equals(SIGN) || pos.equals(BACK);
    }

    /** Puts the button and the sign in the room. Called with the room's wall, every new game. */
    public static void place(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) return;
        level.setBlock(BACK, Blocks.AMETHYST_BLOCK.defaultBlockState(), 3);
        level.setBlock(BUTTON, Blocks.BAMBOO_BUTTON.defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.WALL)
                .setValue(ButtonBlock.FACING, Direction.NORTH), 3);
        level.setBlock(SIGN, Blocks.BAMBOO_WALL_SIGN.defaultBlockState()
                .setValue(WallSignBlock.FACING, Direction.NORTH), 3);
        if (level.getBlockEntity(SIGN) instanceof SignBlockEntity sign) {
            SignText text = new SignText()
                    .setMessage(0, Component.literal("AROMA MATCH").withStyle(ChatFormatting.BOLD))
                    .setMessage(1, Component.literal("Find the pairs"))
                    .setMessage(2, Component.literal("by smell alone!"))
                    .setMessage(3, Component.literal("Press the button"))
                    .setColor(DyeColor.PURPLE)
                    .setHasGlowingText(true);
            sign.setText(text, true);
            sign.setWaxed(true);
            sign.setChanged();
            level.sendBlockUpdated(SIGN, level.getBlockState(SIGN), level.getBlockState(SIGN), 3);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Client side
    // ─────────────────────────────────────────────────────────────────────────

    private static void openOnClient() {
        try {
            Class.forName("com.ovrtechnology.tutorial.demo.client.AromaMatchScreen")
                    .getMethod("open").invoke(null);
        } catch (ReflectiveOperationException e) {
            AromaAffect.LOGGER.error("Failed to open Aroma Match", e);
        }
    }
}
