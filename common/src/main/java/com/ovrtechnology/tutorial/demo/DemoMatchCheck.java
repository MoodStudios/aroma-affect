package com.ovrtechnology.tutorial.demo;

import com.ovrtechnology.AromaAffect;
import com.ovrtechnology.trigger.ScentPriority;
import com.ovrtechnology.trigger.ScentTrigger;
import com.ovrtechnology.trigger.ScentTriggerManager;
import com.ovrtechnology.trigger.ScentTriggerSource;
import com.ovrtechnology.tutorial.demo.client.AromaMatchScreen;
import com.ovrtechnology.tutorial.demo.client.DemoAreaHintHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Test of Aroma Match, run by {@link DemoAutopilot} with {@code AROMAAFFECT_DEMO_MATCHCHECK=1}: the button in the
 * Omara room, then a bot that plays a whole game the way a visitor would, clicking the cards on the screen. It
 * remembers each card by the scent the device was actually sent when it turned it, never by peeking, so the game
 * can only be won if every card plays its own scent. Logged with the {@code [matchcheck]} prefix, with screenshots.
 */
final class DemoMatchCheck {

    private static final String TAG = "[matchcheck] ";
    private static final int PLAY_FROM = 230;
    private static final int PLAY_LIMIT = 20 * 240;
    /** A visitor takes a moment between cards. */
    private static final int THINK_TICKS = 8;

    private static int failures = 0;
    private static final Map<Integer, String> smelled = new HashMap<>();
    private static int seenFlips = 0;
    private static int lastClicked = -1;
    private static int readyFor = 0;
    private static boolean triedEarly = false;
    private static final Set<String> shots = new java.util.HashSet<>();
    private static int phaseSeenAt = 0;
    private static String phaseSeen = "";
    private static int wonAt = -1;
    private static int foreignBlocked = 0;
    private static boolean closed = false;

    private DemoMatchCheck() {
    }

    static boolean enabled() {
        String value = System.getenv("AROMAAFFECT_DEMO_MATCHCHECK");
        return value != null && !value.isBlank() && !value.equals("0");
    }

    /** @return true once the check is over */
    static boolean tick(Minecraft mc, int ticks, java.util.function.Consumer<String> shot) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return false;

        if (ticks < PLAY_FROM) {
            setUp(mc, server, ticks, shot);
            return false;
        }
        if (!(mc.screen instanceof AromaMatchScreen game)) {
            // Closed by the bot's own Back to the Room: the end of the check
            if (closed) return finish();
            if (wonAt >= 0 || ticks == PLAY_FROM) {
                check("the game is open", false);
                return finish();
            }
            return false;
        }
        int t = ticks - PLAY_FROM;
        if (wonAt < 0 && t > PLAY_LIMIT) {
            check("the bot finished the game in " + PLAY_LIMIT / 20 + " s", false);
            game.newGame();
            wonAt = ticks;
        }
        if (wonAt < 0) {
            play(mc, game, ticks, shot);
            return false;
        }
        return afterWin(mc, game, ticks - wonAt, shot);
    }

    private static void setUp(Minecraft mc, MinecraftServer server, int ticks, java.util.function.Consumer<String> shot) {
        switch (ticks) {
            case 140, 150 -> mc.setScreen(null);
            case 155 -> DemoWalkaroundCheck.onServer(server, player -> {
                var level = DemoWalkaroundCheck.level(player);
                check("the button is on the wall", level.getBlockState(DemoAromaMatch.BUTTON).is(Blocks.BAMBOO_BUTTON));
                check("the wall behind it is amethyst", level.getBlockState(DemoAromaMatch.BACK).is(Blocks.AMETHYST_BLOCK));
                check("the sign says Aroma Match", level.getBlockEntity(DemoAromaMatch.SIGN) instanceof SignBlockEntity sign
                        && sign.getFrontText().getMessage(0, false).getString().contains("AROMA MATCH"));
                player.teleportTo(level, -19.5, 21, -266.5, Set.of(), 0.0F, 10.0F, false);
                // The guide follows the player; out of the way of the button for the hint and the picture
                for (var guide : level.getEntitiesOfClass(com.ovrtechnology.tutorial.oliver.TutorialOliverEntity.class,
                        player.getBoundingBox().inflate(48))) {
                    guide.teleportTo(-17.5, 21, -269.5);
                }
            });
            case 165, 178 -> DemoWalkaroundCheck.onServer(server, player -> {
                for (var guide : DemoWalkaroundCheck.level(player).getEntitiesOfClass(
                        com.ovrtechnology.tutorial.oliver.TutorialOliverEntity.class, player.getBoundingBox().inflate(48))) {
                    guide.teleportTo(-17.5, 21, -269.5);
                }
                DemoWalkaroundCheck.lookAt(player, Vec3.atCenterOf(DemoAromaMatch.BUTTON));
            });
            case 185 -> {
                String hint = DemoAreaHintHud.currentHint().text();
                AromaAffect.LOGGER.info(TAG + "button hint: '{}'", hint);
                check("looking at the button says to play", hint.equals("Right Click to play Aroma Match"));
                shot.accept("match_button");
            }
            case 190 -> DemoWalkaroundCheck.onServer(server, player -> {
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(DemoAromaMatch.BUTTON), Direction.NORTH,
                        DemoAromaMatch.BUTTON, false);
                player.gameMode.useItemOn(player, DemoWalkaroundCheck.level(player), player.getMainHandItem(),
                        InteractionHand.MAIN_HAND, hit);
            });
            case 197 -> shot.accept("match_deal");
            case 205 -> {
                check("pressing the button opens Aroma Match", mc.screen instanceof AromaMatchScreen);
                check("the HUD is hidden behind the game", mc.options.hideGui);
                check("the device is reserved for the game", ScentTriggerManager.getInstance().isExclusive());
                boolean omara = ScentTriggerManager.getInstance().trigger(ScentTrigger.fromOmaraDevice("Machina", 40, 1.0));
                check("an Omara device can't play during the game", !omara);
                if (mc.screen instanceof AromaMatchScreen game) {
                    check("the board has twice as many cards as pairs", game.cardCount() == game.pairs() * 2);
                    boolean allDown = true;
                    for (int i = 0; i < game.cardCount(); i++) allDown &= !game.isUp(i) && !game.isMatched(i);
                    check("every card starts face down", allDown);
                    AromaAffect.LOGGER.info(TAG + "board: {} cards, {} pairs", game.cardCount(), game.pairs());
                }
            }
            case 225 -> shot.accept("match_board");
            default -> {
            }
        }
    }

    private static void play(Minecraft mc, AromaMatchScreen game, int ticks, java.util.function.Consumer<String> shot) {
        DemoIdleHandler.poke();

        // What the nose got: the scent the device is playing right after a card was turned
        while (game.flips() > seenFlips) {
            seenFlips++;
            String playing = ScentTriggerManager.getInstance().getActiveScentOptional()
                    .map(ScentTrigger::scentName).orElse("");
            smelled.put(lastClicked, playing);
            if (!playing.equals(game.scentOf(lastClicked))) {
                check("card " + lastClicked + " plays its own scent (" + game.scentOf(lastClicked) + "), device got '" + playing + "'", false);
            }
            AromaAffect.LOGGER.info(TAG + "turned card {}: smelled {}", lastClicked, playing);
        }

        // Every Omara device in the room keeps trying to puff while the player stands there
        if (ticks % 40 == 0 && !ScentTriggerManager.getInstance().trigger(ScentTrigger.fromOmaraDevice("Winter", 40, 1.0))) {
            foreignBlocked++;
        }

        String phase = game.phaseName();
        if (!phase.equals(phaseSeen)) {
            phaseSeen = phase;
            phaseSeenAt = ticks;
        }
        int inPhase = ticks - phaseSeenAt;
        shotOnce("SMELL_FIRST", phase, inPhase, 24, "match_smelling", shot);
        shotOnce("PICK_SECOND", phase, inPhase, 4, "match_pick_second", shot);
        shotOnce("MISS", phase, inPhase, 6, "match_miss", shot);
        shotOnce("MATCH", phase, inPhase, 4, "match_pair", shot);

        if (phase.equals("SMELL_FIRST") && inPhase == 10 && !triedEarly) {
            // A visitor clicking the next card before the first one's scent is over
            triedEarly = true;
            int before = game.flips();
            int other = firstDown(game, -1);
            click(game, other);
            check("no second card while the first is still smelling", game.flips() == before && !game.isUp(other));
        }

        if (game.won()) {
            wonAt = ticks;
            AromaAffect.LOGGER.info(TAG + "won: {} pairs, {} tries, {} stars, {} flips; {} Omara puffs kept out",
                    game.pairsFound(), game.tries(), game.stars(), game.flips(), foreignBlocked);
            check("all pairs found", game.pairsFound() == game.pairs());
            boolean allMatched = true;
            for (int i = 0; i < game.cardCount(); i++) allMatched &= game.isMatched(i);
            check("every card ends matched", allMatched);
            check("Omara devices were kept out during the game", foreignBlocked > 0);
            return;
        }

        if (!game.canPick()) {
            readyFor = 0;
            return;
        }
        if (++readyFor < THINK_TICKS) return;
        readyFor = 0;
        int target = choose(game);
        if (target >= 0) click(game, target);
    }

    /** A player with a perfect memory for smells: a known twin first, else a card not smelled yet. */
    private static int choose(AromaMatchScreen game) {
        List<Integer> down = new ArrayList<>();
        int up = -1;
        for (int i = 0; i < game.cardCount(); i++) {
            if (game.isMatched(i)) continue;
            if (game.isUp(i)) up = i;
            else down.add(i);
        }
        if (up >= 0) {
            String scent = smelled.get(up);
            for (int i : down) if (scent != null && scent.equals(smelled.get(i))) return i;
        } else {
            for (int a : down) {
                for (int b : down) {
                    if (a != b && smelled.get(a) != null && smelled.get(a).equals(smelled.get(b))) return a;
                }
            }
        }
        for (int i : down) if (!smelled.containsKey(i)) return i;
        return down.isEmpty() ? -1 : down.get(0);
    }

    private static boolean afterWin(Minecraft mc, AromaMatchScreen game, int t, java.util.function.Consumer<String> shot) {
        DemoIdleHandler.poke();
        switch (t) {
            case 40 -> shot.accept("match_win");
            case 60 -> {
                pressButton(mc, "New Game");
                check("New Game starts a fresh board", game.pairsFound() == 0 && game.tries() == 0
                        && game.phaseName().equals("DEALING"));
                boolean allDown = true;
                for (int i = 0; i < game.cardCount(); i++) allDown &= !game.isUp(i) && !game.isMatched(i);
                check("New Game turns every card face down", allDown);
            }
            case 90 -> shot.accept("match_new_game");
            case 100 -> {
                closed = true;
                pressButton(mc, "Back to the Room");
                check("Back to the Room closes the game", mc.screen == null);
                check("the HUD is back", !mc.options.hideGui);
                check("the device is free again", !ScentTriggerManager.getInstance().isExclusive()
                        && ScentTriggerManager.getInstance().trigger(ScentTrigger.create(
                        "Machina", ScentTriggerSource.CUSTOM_EVENT, ScentPriority.HIGH, 20, 0.2)));
            }
            case 120 -> {
                return finish();
            }
            default -> {
            }
        }
        return false;
    }

    private static boolean finish() {
        if (failures == 0) {
            AromaAffect.LOGGER.info(TAG + "PASSED");
        } else {
            AromaAffect.LOGGER.error(TAG + "FAILED: {} checks", failures);
        }
        return true;
    }

    private static void shotOnce(String phase, String now, int inPhase, int at, String name,
                                 java.util.function.Consumer<String> shot) {
        if (now.equals(phase) && inPhase == at && shots.add(name)) shot.accept(name);
    }

    private static int firstDown(AromaMatchScreen game, int except) {
        for (int i = 0; i < game.cardCount(); i++) {
            if (i != except && !game.isUp(i) && !game.isMatched(i)) return i;
        }
        return -1;
    }

    /** A left click on the card, where it is on the screen. */
    private static void click(AromaMatchScreen game, int index) {
        if (index < 0) return;
        lastClicked = index;
        double[] at = game.cardCenterOnScreen(index);
        game.mouseClicked(new MouseButtonEvent(at[0], at[1], new MouseButtonInfo(0, 0)), false);
    }

    private static void pressButton(Minecraft mc, String label) {
        if (mc.screen == null) return;
        for (var child : mc.screen.children()) {
            if (child instanceof net.minecraft.client.gui.components.Button button && button.active
                    && button.getMessage().getString().contains(label)) {
                button.onPress(new MouseButtonInfo(0, 0));
                return;
            }
        }
        check("button '" + label + "' is on the screen", false);
    }

    private static void check(String what, boolean ok) {
        if (ok) {
            AromaAffect.LOGGER.info(TAG + "ok: {}", what);
        } else {
            failures++;
            AromaAffect.LOGGER.error(TAG + "FAILED: {}", what);
        }
    }
}
