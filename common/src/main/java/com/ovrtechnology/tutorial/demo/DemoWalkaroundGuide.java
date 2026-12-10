package com.ovrtechnology.tutorial.demo;

import com.ovrtechnology.tutorial.oliver.TutorialOliverEntity;
import dev.architectury.networking.NetworkManager;
import net.minecraft.resources.ResourceLocation;
import com.ovrtechnology.AromaAffect;
import com.ovrtechnology.network.TutorialScentZoneNetworking;
import com.ovrtechnology.tutorial.TutorialModule;
import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.BlockEvent;
import dev.architectury.event.events.common.InteractionEvent;
import dev.architectury.event.events.common.TickEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Guidance for the free area (Walkaround, and the end of the guided demo, which wakes up in the same place):
 * a hint when the player walks up to something that gives a scent, a hint on arrival, a guide villager
 * that gives a hint every time it is clicked, and a cake and a stove in the house kitchen that give scents.
 * <p>
 * Everything here is placed by code, so the template map does not have to change.
 */
public final class DemoWalkaroundGuide {

    /**
     * Chests in the free area holding something that leads to a scent, by what they hold. The client
     * shows "Right Click to take ..." when the player looks at one (see DemoAreaHintHud).
     */
    private static final Map<net.minecraft.world.item.Item, String> CHEST_ITEMS = Map.of(
            net.minecraft.world.item.Items.BEEF, "beef",
            net.minecraft.world.item.Items.PORKCHOP, "beef",
            net.minecraft.world.item.Items.APPLE, "apple",
            net.minecraft.world.item.Items.FLINT_AND_STEEL, "flint",
            net.minecraft.world.item.Items.HONEY_BOTTLE, "honey"
    );

    /**
     * What the guide says when the player arrives, in the tutorial's dialogue box, one short page at a
     * time (a blank line starts a page). The countdown waits until the player closes it.
     */
    private static final String INTRO_TEXT =
            "Hi, I'm the Aroma Guide! There are 16 scents to find around here.\n\n"
                    + "Open chests, use what you find and explore.\n\n"
                    + "Switch items with 1-9 or the mouse wheel.\n\n"
                    + "I'll follow you around. Right click me any time for a hint!";
    /** The introduction's dialogue id; closing it lets the countdown go on. */
    public static final String INTRO_DIALOGUE_ID = "demo_guide_intro";
    /** Ticks after arriving before the guide speaks, so it has caught up and the client knows it. */
    private static final int INTRO_DELAY_TICKS = 30;
    private static final String GUIDE_DIALOGUE_ID = "demo_guide";

    /** One hint per scent: where to find it and what to do there. The guide only gives the ones still missing. */
    private record ScentHint(String scent, BlockPos at, String text) {}

    // Places only, no compass directions: players have no compass. The big house is in the middle,
    // the little pond with the beach next to where the guide waits, the ore rocks and the lava pool
    // past it, the snow, the stable and the swamp on the far side, the forest, desert and jungle.
    private static final List<ScentHint> SCENT_HINTS = List.of(
            new ScentHint("Sweet", new BlockPos(22, 22, -239), "There's a cake on the kitchen counter of the big house. Right click it!"),
            new ScentHint("Savory Spice", new BlockPos(18, 22, -243), "Light the furnace in the kitchen of the big house and get cozy."),
            new ScentHint("Timber", new BlockPos(9, 21, -243), "Wooden chests smell of timber. Walk up to the chest by the campfire next to the big house and look at it."),
            new ScentHint("Barnyard", new BlockPos(77, 20, -235), "The horses at the stable love apples. Grab one from the chest at the stable and feed them."),
            new ScentHint("Kindred", new BlockPos(44, 20, -223), "The cat in the little house by the swamp would love some attention. Right click it."),
            new ScentHint("Smoky", new BlockPos(-3, 20, -278), "Next to the lava pool by the ore rocks there's a chest on a fallen log. Take the flint & steel from it and light the campfire beside it."),
            new ScentHint("Machina", new BlockPos(8, 20, -293), "Mine the red redstone ore at the ore rocks, by the lava pool."),
            new ScentHint("Terra Silva", new BlockPos(-2, 21, -290), "Mine the iron, gold or coal ore at the ore rocks, by the lava pool."),
            new ScentHint("Evergreen", new BlockPos(-6, 21, -251), "Look for the foxes in the forest beside the big house, or pick some sweet berries there."),
            new ScentHint("Floral", new BlockPos(56, 20, -233), "Pick some flowers from the meadow by the stable."),
            new ScentHint("Marine", new BlockPos(25, 19, -276), "Go touch the water of the little pond near where we met."),
            new ScentHint("Beach", new BlockPos(18, 20, -276), "Walk on the sand of the little beach by the pond, near where we met."),
            new ScentHint("Winter", new BlockPos(60, 20, -282), "Feeling warm? Find the snowy corner where the polar bears live."),
            new ScentHint("Petrichor", new BlockPos(54, 20, -222), "Walk into the swamp next to the cat's little house."),
            new ScentHint("Citrus", new BlockPos(18, 20, -204), "Visit the jungle next to the desert, where the pandas and parrots are."),
            new ScentHint("Desert", new BlockPos(-2, 23, -212), "Follow the path into the desert, next to the jungle.")
    );

    private static final ResourceLocation CHESTS_PACKET =
            ResourceLocation.fromNamespaceAndPath(com.ovrtechnology.AromaAffect.MOD_ID, "demo_hint_chests");
    /** Client side: whether the player is in the free area, where the crosshair hints show. */
    private static volatile boolean clientHintsOn = false;
    /** Client side: the free area's chests that lead to a scent, and what they hold. */
    private static volatile Map<BlockPos, String> clientChests = Map.of();
    /** Players who were sent the chests, so leaving the area turns the hints off once. */
    private static final java.util.Set<UUID> hintsOn = ConcurrentHashMap.newKeySet();
    /** The chests found by the last scan, kept for the next player. */
    private static Map<BlockPos, String> chests = null;
    private static final ResourceLocation SAY_PACKET =
            ResourceLocation.fromNamespaceAndPath(com.ovrtechnology.AromaAffect.MOD_ID, "demo_guide_say");
    /** Server tick at which each player who just arrived hears the guide's introduction. */
    private static final Map<UUID, Long> introAt = new ConcurrentHashMap<>();
    private static final ResourceLocation FOUND_PACKET =
            ResourceLocation.fromNamespaceAndPath(com.ovrtechnology.AromaAffect.MOD_ID, "demo_scent_found");
    /** Scents each player has found, as their counter reports them. */
    private static final Map<UUID, java.util.Set<String>> found = new ConcurrentHashMap<>();
    /** How many times each player has asked the guide since the last scent; picks the hint. */
    private static final Map<UUID, Integer> guideTurn = new ConcurrentHashMap<>();

    public static final BlockPos CAKE_POS = new BlockPos(22, 22, -239);
    /**
     * Campfire next to the flint & steel chest (on the fallen log by the lava pool). It starts out,
     * and the flint & steel only lights this one, so its use is clear and nothing else burns.
     */
    public static final BlockPos FLINT_CAMPFIRE = new BlockPos(-3, 20, -278);
    /** Sign on the flint & steel chest. */
    public static final BlockPos FLINT_SIGN = new BlockPos(-1, 22, -281);
    private static final BlockPos GUIDE_POS = new BlockPos(23, 20, -256);
    private static final float GUIDE_YAW = 23.0f;
    private static final String GUIDE_TAG = "aromaaffect_scent_guide";
    private static final long CAKE_COOLDOWN_MS = 5000;
    /** Furnace on the kitchen counter, used as the stove. */
    public static final BlockPos STOVE_POS = new BlockPos(18, 22, -243);
    private static final int STOVE_LIT_TICKS = 20 * 12;

    private static final int CHECK_INTERVAL = 10;

    private static boolean initialized = false;
    private static int tickCounter = 0;
    private static long serverTicks = 0;

    /** Area hint id showing for each player, or nothing. */
    private static final Map<UUID, Long> lastCake = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> lastStove = new ConcurrentHashMap<>();

    /**
     * Scents that only the biome gives in the free area. Passive mode lets nearby water, animals
     * and blocks win over the biome, so on their own these never played (Marine on the beach, the
     * llamas in the desert): walking into the biome gives the scent directly.
     */
    private static final Map<String, String> BIOME_SCENTS = Map.of(
            "minecraft:beach", "Beach",
            "minecraft:desert", "Desert",
            "minecraft:swamp", "Petrichor",
            "minecraft:jungle", "Citrus");
    private static final Map<UUID, String> lastBiome = new ConcurrentHashMap<>();
    /** Server tick at which the stove goes out, or -1 when it is out. */
    private static long stoveOutAt = -1;

    private DemoWalkaroundGuide() {
    }

    public static void init() {
        if (initialized) return;
        initialized = true;

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, FOUND_PACKET, (buf, context) -> {
            String scent = buf.readUtf();
            context.queue(() -> {
                if (context.getPlayer() instanceof ServerPlayer player) {
                    if (found.computeIfAbsent(player.getUUID(), id -> ConcurrentHashMap.newKeySet()).add(scent)) {
                        // The next question starts again from the closest one still missing
                        guideTurn.remove(player.getUUID());
                    }
                }
            });
        });

        NetworkManager.registerReceiver(NetworkManager.Side.S2C, CHESTS_PACKET, (buf, context) -> {
            boolean on = buf.readBoolean();
            int count = buf.readVarInt();
            Map<BlockPos, String> received = new java.util.HashMap<>();
            for (int i = 0; i < count; i++) {
                received.put(BlockPos.of(buf.readLong()), buf.readUtf());
            }
            context.queue(() -> {
                clientChests = Map.copyOf(received);
                clientHintsOn = on;
            });
        });

        NetworkManager.registerReceiver(NetworkManager.Side.S2C, SAY_PACKET, (buf, context) -> {
            int entityId = buf.readVarInt();
            String dialogueId = buf.readUtf();
            String text = buf.readUtf();
            context.queue(() -> openDialogueOnClient(entityId, dialogueId, text));
        });

        TickEvent.SERVER_POST.register(server -> {
            serverTicks++;
            if (!introAt.isEmpty()) {
                for (Map.Entry<UUID, Long> entry : introAt.entrySet()) {
                    if (serverTicks < entry.getValue()) continue;
                    introAt.remove(entry.getKey());
                    ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                    if (player != null && player.level() instanceof ServerLevel level && TutorialModule.isActive(level)) {
                        say(player, ensureGuide(level), INTRO_DIALOGUE_ID, INTRO_TEXT);
                        DemoTimerHandler.pause(player);
                    }
                }
            }
            if (stoveOutAt >= 0 && serverTicks >= stoveOutAt) {
                stoveOutAt = -1;
                ServerLevel overworld = server.overworld();
                if (TutorialModule.isActive(overworld)) setStoveLit(overworld, false);
            }
            if (++tickCounter < CHECK_INTERVAL) return;
            tickCounter = 0;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.level() instanceof ServerLevel level && TutorialModule.isActive(level)) {
                    tickPlayer(player, level);
                }
            }
        });

        InteractionEvent.RIGHT_CLICK_BLOCK.register((player, hand, pos, direction) -> {
            if (player.getItemInHand(hand).is(net.minecraft.world.item.Items.FLINT_AND_STEEL) && !pos.equals(FLINT_CAMPFIRE)
                    && (player.level().isClientSide() ? clientHintsOn() : hintsOn.contains(player.getUUID()))) {
                // In the free area the flint & steel only lights the campfire by its chest
                return InteractionResult.FAIL;
            }
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
            if (!(serverPlayer.level() instanceof ServerLevel level) || !TutorialModule.isActive(level)) return InteractionResult.PASS;
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (pos.equals(CAKE_POS) && level.getBlockState(pos).is(Blocks.CAKE)) {
                smellCake(serverPlayer, level);
                // The cake stays whole for the next bite and the next visitor
                return InteractionResult.SUCCESS;
            }
            if (pos.equals(STOVE_POS) && level.getBlockState(pos).is(Blocks.FURNACE)) {
                lightStove(serverPlayer, level);
                // Lit by hand, no furnace screen
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });

        BlockEvent.BREAK.register((level, pos, state, player, xp) ->
                (pos.equals(CAKE_POS) && state.is(Blocks.CAKE)) || pos.equals(STOVE_POS)
                        ? EventResult.interruptFalse() : EventResult.pass());

        InteractionEvent.INTERACT_ENTITY.register((player, entity, hand) -> {
            if (!entity.getTags().contains(GUIDE_TAG)) return EventResult.pass();
            if (player instanceof ServerPlayer serverPlayer && hand == InteractionHand.MAIN_HAND) {
                talkToGuide(serverPlayer, entity);
            }
            // No trading screen, on either side
            return EventResult.interruptTrue();
        });
    }

    /**
     * Sets up the free area for a player who just arrived: pickaxe, cake, guide and the first hint.
     * Called once the player is standing in the area.
     */
    public static void onArrive(ServerPlayer player, boolean giveTools) {
        if (!(player.level() instanceof ServerLevel level)) return;
        // No "<player> has made the advancement ..." in the chat of a station
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_ANNOUNCE_ADVANCEMENTS)
                .set(false, level.getServer());
        if (giveTools) {
            DemoFinalArea.giveTools(player);
        }
        found.remove(player.getUUID());
        // Scan the chests again, in case the map changed, and send them with the next check
        chests = null;
        hintsOn.remove(player.getUUID());
        placeCake(level);
        stoveOutAt = -1;
        setStoveLit(level, false);
        putOutFlintCampfire(level);
        ensureGuide(level).setFollowing(player);
        introAt.put(player.getUUID(), serverTicks + INTRO_DELAY_TICKS);
    }

    /** The session ended (End Demo or time up): the guide's pending introduction is not said. */
    public static void cancelIntro(UUID playerId) {
        introAt.remove(playerId);
    }

    public static void resetPlayer(UUID playerId) {
        hintsOn.remove(playerId);
        found.remove(playerId);
        guideTurn.remove(playerId);
        introAt.remove(playerId);
        lastCake.remove(playerId);
        lastStove.remove(playerId);
        lastBiome.remove(playerId);
    }

    // ─────────────────────────────────────────────────────────────────────────

    private static void tickPlayer(ServerPlayer player, ServerLevel level) {
        UUID id = player.getUUID();
        if (!DemoFinalArea.contains(level, player.blockPosition())) {
            if (hintsOn.remove(id)) {
                sendChests(player, false, Map.of());
            }
            return;
        }
        if (hintsOn.add(id)) {
            sendChests(player, true, findChests(level));
        }

        String biome = level.getBiome(player.blockPosition()).unwrapKey()
                .map(key -> key.location().toString()).orElse("");
        if (!biome.equals(lastBiome.put(id, biome)) && BIOME_SCENTS.containsKey(biome)) {
            TutorialScentZoneNetworking.sendScentTrigger(player, BIOME_SCENTS.get(biome), 1.0, "biome_" + biome);
        }
    }

    /** The free area's chests and barrels holding beef, apples, flint & steel or honey. */
    private static Map<BlockPos, String> findChests(ServerLevel level) {
        if (chests != null) return chests;
        Map<BlockPos, String> result = new java.util.HashMap<>();
        for (int cx = DemoFinalArea.MIN_X >> 4; cx <= DemoFinalArea.MAX_X >> 4; cx++) {
            for (int cz = DemoFinalArea.MIN_Z >> 4; cz <= DemoFinalArea.MAX_Z >> 4; cz++) {
                for (net.minecraft.world.level.block.entity.BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (!(be instanceof net.minecraft.world.Container container)) continue;
                    for (int i = 0; i < container.getContainerSize(); i++) {
                        String kind = CHEST_ITEMS.get(container.getItem(i).getItem());
                        if (kind != null) {
                            result.put(be.getBlockPos().immutable(), kind);
                            break;
                        }
                    }
                }
            }
        }
        AromaAffect.LOGGER.info("Walkaround chests with hints: {}", result);
        chests = Map.copyOf(result);
        return chests;
    }

    private static void sendChests(ServerPlayer player, boolean on, Map<BlockPos, String> list) {
        net.minecraft.network.RegistryFriendlyByteBuf buf = new net.minecraft.network.RegistryFriendlyByteBuf(
                io.netty.buffer.Unpooled.buffer(), player.registryAccess());
        buf.writeBoolean(on);
        buf.writeVarInt(list.size());
        list.forEach((pos, kind) -> {
            buf.writeLong(pos.asLong());
            buf.writeUtf(kind);
        });
        NetworkManager.sendToPlayer(player, CHESTS_PACKET, buf);
    }

    /** Puts out the campfire by the flint & steel chest, so the next visitor has something to light. */
    private static void putOutFlintCampfire(ServerLevel level) {
        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(FLINT_CAMPFIRE);
        if (state.getBlock() instanceof net.minecraft.world.level.block.CampfireBlock
                && state.getValue(net.minecraft.world.level.block.CampfireBlock.LIT)) {
            level.setBlock(FLINT_CAMPFIRE, state.setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false), 3);
        }
        // The map's sign over the chest said "Burn the Logs", which sent players to the fallen log
        if (level.getBlockEntity(FLINT_SIGN) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign) {
            net.minecraft.world.level.block.entity.SignText text = sign.getFrontText()
                    .setMessage(0, net.minecraft.network.chat.Component.empty())
                    .setMessage(1, net.minecraft.network.chat.Component.literal("Light the"))
                    .setMessage(2, net.minecraft.network.chat.Component.literal("Campfire"))
                    .setMessage(3, net.minecraft.network.chat.Component.empty());
            sign.setText(text, true);
        }
    }

    private static void placeCake(ServerLevel level) {
        if (level.getBlockState(CAKE_POS).isAir()) {
            level.setBlock(CAKE_POS, Blocks.CAKE.defaultBlockState(), 3);
        }
    }

    private static void smellCake(ServerPlayer player, ServerLevel level) {
        level.playSound(null, CAKE_POS, SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.8f, 1.1f);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                CAKE_POS.getX() + 0.5, CAKE_POS.getY() + 0.6, CAKE_POS.getZ() + 0.5, 6, 0.25, 0.15, 0.25, 0.0);

        long now = System.currentTimeMillis();
        Long last = lastCake.get(player.getUUID());
        if (last != null && now - last < CAKE_COOLDOWN_MS) return;
        lastCake.put(player.getUUID(), now);
        TutorialScentZoneNetworking.sendScentTrigger(player, "Sweet", 1.0, "kitchen_cake");
    }

    private static void lightStove(ServerPlayer player, ServerLevel level) {
        setStoveLit(level, true);
        stoveOutAt = serverTicks + STOVE_LIT_TICKS;
        level.playSound(null, STOVE_POS, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6f, 1.2f);
        level.playSound(null, STOVE_POS, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1.0f, 1.0f);
        level.sendParticles(ParticleTypes.FLAME,
                STOVE_POS.getX() + 0.5, STOVE_POS.getY() + 0.4, STOVE_POS.getZ() + 0.5, 8, 0.2, 0.15, 0.2, 0.01);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                STOVE_POS.getX() + 0.5, STOVE_POS.getY() + 1.0, STOVE_POS.getZ() + 0.5, 2, 0.1, 0.1, 0.1, 0.01);

        long now = System.currentTimeMillis();
        Long last = lastStove.get(player.getUUID());
        if (last != null && now - last < CAKE_COOLDOWN_MS) return;
        lastStove.put(player.getUUID(), now);
        TutorialScentZoneNetworking.sendScentTrigger(player, "Savory Spice", 1.0, "kitchen_stove");
    }

    private static void setStoveLit(ServerLevel level, boolean lit) {
        BlockState state = level.getBlockState(STOVE_POS);
        if (state.is(Blocks.FURNACE) && state.getValue(AbstractFurnaceBlock.LIT) != lit) {
            level.setBlock(STOVE_POS, state.setValue(AbstractFurnaceBlock.LIT, lit), 3);
        }
    }

    static boolean isStoveLit(ServerLevel level) {
        BlockState state = level.getBlockState(STOVE_POS);
        return state.is(Blocks.FURNACE) && state.getValue(AbstractFurnaceBlock.LIT);
    }

    /**
     * The guide is the tutorial's Aroma Guide (Oliver), following the player around the free area so
     * the hints for the closest missing scent can be asked anywhere. An Oliver isn't a plain villager,
     * so passive mode doesn't take standing next to it for Kindred.
     */
    private static TutorialOliverEntity ensureGuide(ServerLevel level) {
        level.getChunk(GUIDE_POS);
        AABB around = new AABB(GUIDE_POS).inflate(48);
        TutorialOliverEntity guide = null;
        for (Villager villager : level.getEntitiesOfClass(Villager.class, around, v -> v.getTags().contains(GUIDE_TAG))) {
            if (villager instanceof TutorialOliverEntity oliver && guide == null) {
                guide = oliver;
            } else {
                // The plain villager of earlier builds, or a second guide
                villager.discard();
            }
        }
        if (guide != null) return guide;

        guide = new TutorialOliverEntity(com.ovrtechnology.tutorial.oliver.TutorialOliverRegistry.TUTORIAL_OLIVER.get(), level);
        guide.snapTo(GUIDE_POS.getX() + 0.5, GUIDE_POS.getY(), GUIDE_POS.getZ() + 0.5, GUIDE_YAW, 0.0f);
        guide.setYHeadRot(GUIDE_YAW);
        guide.setYBodyRot(GUIDE_YAW);
        guide.setHomePos(GUIDE_POS, GUIDE_YAW);
        guide.setPersistenceRequired();
        guide.addTag(GUIDE_TAG);
        level.addFreshEntity(guide);
        AromaAffect.LOGGER.info("Aroma Guide placed at {}", GUIDE_POS);
        return guide;
    }

    private static void talkToGuide(ServerPlayer player, Entity guide) {
        player.level().playSound(null, guide.getX(), guide.getY(), guide.getZ(),
                SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0f, 1.0f);
        say(player, guide, GUIDE_DIALOGUE_ID, guideHint(player));
    }

    /** Client side: whether the crosshair hints are on (the player is in the free area). */
    public static boolean clientHintsOn() {
        return clientHintsOn;
    }

    /** Client side: what the chest at a spot holds ("beef", "apple", "flint", "honey"), or null. */
    @org.jetbrains.annotations.Nullable
    public static String clientChestAt(BlockPos pos) {
        return clientChests.get(pos);
    }

    /** Client side: forgets the hints when the player leaves the world. */
    public static void clearClientNote() {
        clientHintsOn = false;
        clientChests = Map.of();
    }

    /** Opens the tutorial's dialogue box with the guide saying the text, instead of a corner popup. */
    private static void say(ServerPlayer player, Entity guide, String dialogueId, String text) {
        AromaAffect.LOGGER.info("[guide] says to {}: {}", player.getName().getString(), text);
        net.minecraft.network.RegistryFriendlyByteBuf buf = new net.minecraft.network.RegistryFriendlyByteBuf(
                io.netty.buffer.Unpooled.buffer(), player.registryAccess());
        buf.writeVarInt(guide.getId());
        buf.writeUtf(dialogueId);
        buf.writeUtf(text);
        NetworkManager.sendToPlayer(player, SAY_PACKET, buf);
    }

    private static void openDialogueOnClient(int entityId, String dialogueId, String text) {
        // Never over the end screen or the pages it opens
        net.minecraft.client.gui.screens.Screen open = net.minecraft.client.Minecraft.getInstance().screen;
        if (com.ovrtechnology.tutorial.finishscreen.client.TutorialFinishScreen.isEndScreen(open)
                || open instanceof com.ovrtechnology.tutorial.demo.client.AromaMatchScreen) {
            AromaAffect.LOGGER.info("[guide] not opening the dialogue over the end screen");
            return;
        }
        try {
            Class.forName("com.ovrtechnology.tutorial.oliver.client.dialogue.TutorialOliverDialogueClient")
                    .getMethod("openText", int.class, String.class, String.class)
                    .invoke(null, entityId, dialogueId, text);
        } catch (ReflectiveOperationException e) {
            AromaAffect.LOGGER.error("Failed to open the guide's dialogue", e);
        }
    }

    /**
     * A hint for the closest scent the player hasn't found yet, naming the place. Talking
     * again right away gives the next closest one, so a player stuck on one can ask for another.
     */
    private static String guideHint(ServerPlayer player) {
        java.util.Set<String> have = found.getOrDefault(player.getUUID(), java.util.Set.of());
        List<ScentHint> missing = new java.util.ArrayList<>();
        for (ScentHint hint : SCENT_HINTS) {
            if (!have.contains(hint.scent())) missing.add(hint);
        }
        if (missing.isEmpty()) {
            if (DemoOmaraGate.inRoom(player.blockPosition())) {
                return "Welcome to the Omara room! These Omara devices puff their scents on their own. "
                        + "Stand close and enjoy them, or press the button by the entrance to play Aroma Match!";
            }
            return "You found all 16 scents! The Omara room is open, follow the trail.";
        }
        BlockPos here = player.blockPosition();
        missing.sort(java.util.Comparator.comparingDouble(h -> h.at().distSqr(here)));
        int index = guideTurn.merge(player.getUUID(), 1, Integer::sum) - 1;
        ScentHint hint = missing.get(index % missing.size());
        String left = missing.size() == 1 ? "Just one scent left: " : missing.size() + " scents left. ";
        return left + hint.scent() + ": " + hint.text() + nearby(here, hint.at());
    }

    /** "It's right around here." when the place is close; otherwise the hint's place name says where. */
    private static String nearby(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        return dx * dx + dz * dz < 8 * 8 ? " It's right around here." : "";
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Client side
    // ─────────────────────────────────────────────────────────────────────────

    /** Tells the server the player's counter found a new scent, so the guide knows what is left. */
    public static void reportFound(String scent) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.getConnection() == null || mc.level == null) return;
        net.minecraft.network.RegistryFriendlyByteBuf buf = new net.minecraft.network.RegistryFriendlyByteBuf(
                io.netty.buffer.Unpooled.buffer(), mc.level.registryAccess());
        buf.writeUtf(scent);
        NetworkManager.sendToServer(FOUND_PACKET, buf);
    }
}
