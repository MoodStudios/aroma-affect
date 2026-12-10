package com.ovrtechnology.tutorial.demo.client;

import com.ovrtechnology.AromaAffect;
import com.ovrtechnology.trigger.ScentPriority;
import com.ovrtechnology.trigger.ScentTrigger;
import com.ovrtechnology.trigger.ScentTriggerManager;
import com.ovrtechnology.trigger.ScentTriggerSource;
import com.ovrtechnology.tutorial.demo.DemoConfig;
import com.ovrtechnology.tutorial.finishscreen.client.ExploreScentsScreen;
import com.ovrtechnology.tutorial.finishscreen.client.TutorialFinishScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Aroma Match: a memory game played by smell alone. The cards lie face down; turning one plays its scent
 * on the Omara device and shows nothing but a puff, so the only way to find its twin is to remember what
 * each card smelled like. A pair found turns both cards over with the scent's name and block.
 * <p>
 * Each card keeps its scent for a few seconds before the next can be turned ({@link DemoConfig#matchSmellTicks}),
 * as long as the device's own pause between scents, so two scents never run into each other. While the game
 * is open the device is reserved for it: the room's Omara devices, scent zones and passive mode stay quiet.
 * <p>
 * Laid out on the same 480x270 canvas as the end screen's pages, in the same style.
 */
public class AromaMatchScreen extends Screen {

    private static final int CANVAS_W = 480;
    private static final int CANVAS_H = 270;

    private static final ResourceLocation OVR_LOGO =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "textures/gui/tutorial/ovr_logo.png");
    private static final int OVR_TEX_W = 881;
    private static final int OVR_TEX_H = 396;
    private static final ResourceLocation MOOD_LOGO =
            ResourceLocation.fromNamespaceAndPath(AromaAffect.MOD_ID, "textures/gui/tutorial/moodlogo.png");
    private static final int MOOD_TEX_W = 735;
    private static final int MOOD_TEX_H = 289;

    // Vanilla container colors, as on the end screen's pages
    private static final int PANEL = 0xFFC6C6C6;
    private static final int PANEL_LIGHT = 0xFFFFFFFF;
    private static final int PANEL_DARK = 0xFF555555;
    private static final int LABEL = 0xFF404040;
    private static final int PURPLE = 0xFF5A2D9A;

    private static final int PANEL_TOP = 62;
    private static final int PANEL_BOTTOM = 242;
    private static final int GRID_TOP = 80;
    private static final int GRID_BOTTOM = 236;
    private static final int GRID_MAX_W = 404;
    private static final int GAP = 8;
    private static final int ROW_GAP = 8;

    // Animation lengths, in ticks
    private static final int DEAL_STAGGER = 2;
    private static final int DEAL_TICKS = 8;
    private static final int FLIP_TICKS = 6;
    private static final int MATCH_TICKS = 18;
    private static final int MISS_TICKS = 22;
    private static final int WIN_IN_TICKS = 12;

    private enum Phase { DEALING, PICK_FIRST, SMELL_FIRST, PICK_SECOND, SMELL_SECOND, MATCH, MISS, WON }

    private static final class Card {
        final ExploreScentsScreen.Scent scent;
        boolean up = false;
        boolean matched = false;
        /** Turned at least once: a small mark so the player knows it was smelled, not what it was. */
        boolean sniffed = false;
        int flipAt = -100;
        int shakeAt = -100;
        int matchAt = -100;
        float hover = 0;
        float hoverBefore = 0;

        Card(ExploreScentsScreen.Scent scent) {
            this.scent = scent;
        }
    }

    /** A spark or a bit of confetti, in canvas coordinates. */
    private static final class Particle {
        float x, y, vx, vy, xBefore, yBefore;
        int life;
        final int maxLife;
        final int color;
        final int size;
        final float gravity;

        Particle(float x, float y, float vx, float vy, int life, int color, int size, float gravity) {
            this.x = this.xBefore = x;
            this.y = this.yBefore = y;
            this.vx = vx;
            this.vy = vy;
            this.life = this.maxLife = life;
            this.color = color;
            this.size = size;
            this.gravity = gravity;
        }
    }

    private final RandomSource random = RandomSource.create();
    private final List<Card> cards = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private final int pairs;
    private final int smellTicks;

    private Phase phase = Phase.DEALING;
    private int phaseAt = 0;
    private int ticks = 0;
    private int first = -1;
    private int second = -1;
    private int tries = 0;
    private int found = 0;
    private int flips = 0;
    private int startedAt = -1;
    private int wonAt = -1;
    private String lastEmitted = "";
    private String lastMatched = "";

    private Boolean hudHiddenBefore = null;
    private boolean reserved = false;

    // Canvas to screen
    private float scale = 1.0f;
    private float offsetX = 0;
    private float offsetY = 0;
    private int mouseCanvasX = -1;
    private int mouseCanvasY = -1;

    // Board layout, from the number of pairs
    private int cols;
    private int cardW;
    private int cardH;
    private int gridX;
    private int gridY;

    public AromaMatchScreen() {
        super(Component.literal("Aroma Match"));
        this.pairs = Math.min(DemoConfig.get().matchPairs(), ExploreScentsScreen.SCENTS.size());
        this.smellTicks = DemoConfig.get().matchSmellTicks();
        deal();
    }

    /** Opens the game, unless the session is already over. Called when the room's button is pressed. */
    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || TutorialFinishScreen.isEndScreen(mc.screen) || mc.screen instanceof AromaMatchScreen) {
            return;
        }
        mc.setScreen(new AromaMatchScreen());
    }

    // ── Game ─────────────────────────────────────────────────────────────────

    /** Shuffles a new board: {@link #pairs} scents picked at random, two cards each. */
    private void deal() {
        List<ExploreScentsScreen.Scent> deck = new ArrayList<>(ExploreScentsScreen.SCENTS);
        Collections.shuffle(deck, new java.util.Random(random.nextLong()));
        cards.clear();
        for (int i = 0; i < pairs; i++) {
            cards.add(new Card(deck.get(i)));
            cards.add(new Card(deck.get(i)));
        }
        Collections.shuffle(cards, new java.util.Random(random.nextLong()));
        particles.clear();
        first = -1;
        second = -1;
        tries = 0;
        found = 0;
        startedAt = -1;
        wonAt = -1;
        lastMatched = "";
        setPhase(Phase.DEALING);
        for (int i = 0; i < cards.size(); i++) {
            cards.get(i).flipAt = -100;
        }
        play(SoundEvents.BOOK_PAGE_TURN, 0.8f, 0.9f);

        cols = pairs;
        cardW = Math.min(56, (GRID_MAX_W - GAP * (cols - 1)) / cols);
        cardH = Math.min(72, Math.round(cardW * 1.3f));
        int gridW = cols * cardW + (cols - 1) * GAP;
        int gridH = 2 * cardH + ROW_GAP;
        gridX = (CANVAS_W - gridW) / 2;
        gridY = GRID_TOP + (GRID_BOTTOM - GRID_TOP - gridH) / 2;
    }

    /** Starts a new board. The "New Game" button. */
    public void newGame() {
        AromaAffect.LOGGER.info("[match] new game");
        deal();
    }

    private void setPhase(Phase next) {
        phase = next;
        phaseAt = ticks;
    }

    /** Turns a card over and plays its scent, if it can be turned now. */
    public boolean pick(int index) {
        if (index < 0 || index >= cards.size()) return false;
        if (phase != Phase.PICK_FIRST && phase != Phase.PICK_SECOND) return false;
        Card card = cards.get(index);
        if (card.up || card.matched) return false;

        card.up = true;
        card.sniffed = true;
        card.flipAt = ticks;
        flips++;
        if (startedAt < 0) startedAt = ticks;
        play(SoundEvents.BOOK_PAGE_TURN, 1.25f, 0.9f);
        play(SoundEvents.SNIFFER_SNIFFING, 1.1f, 1.0f);
        emit(card.scent);

        if (phase == Phase.PICK_FIRST) {
            first = index;
            setPhase(Phase.SMELL_FIRST);
        } else {
            second = index;
            tries++;
            setPhase(Phase.SMELL_SECOND);
        }
        puffs(index);
        return true;
    }

    private void emit(ExploreScentsScreen.Scent scent) {
        String name = scent.deviceName();
        lastEmitted = name;
        boolean sent = ScentTriggerManager.getInstance().triggerExclusive(ScentTrigger.create(
                name, ScentTriggerSource.CUSTOM_EVENT, ScentPriority.HIGH, smellTicks, 1.0));
        AromaAffect.LOGGER.info("[match] card plays '{}' (sent: {})", name, sent);
    }

    @Override
    public void tick() {
        super.tick();
        ticks++;
        int inPhase = ticks - phaseAt;
        switch (phase) {
            case DEALING -> {
                if (inPhase >= cards.size() * DEAL_STAGGER + DEAL_TICKS) setPhase(Phase.PICK_FIRST);
                else if (inPhase % DEAL_STAGGER == 0 && inPhase / DEAL_STAGGER < cards.size()) {
                    play(SoundEvents.BOOK_PAGE_TURN, 0.7f + 0.05f * (inPhase / DEAL_STAGGER), 0.35f);
                }
            }
            case SMELL_FIRST -> {
                if (inPhase >= smellTicks) setPhase(Phase.PICK_SECOND);
                else if (inPhase % 6 == 0) puffs(first);
            }
            case SMELL_SECOND -> {
                if (inPhase % 6 == 0 && inPhase < smellTicks) puffs(second);
                if (inPhase >= smellTicks) resolve();
            }
            case MATCH -> {
                if (inPhase >= MATCH_TICKS) {
                    if (found >= pairs) win();
                    else setPhase(Phase.PICK_FIRST);
                }
            }
            case MISS -> {
                if (inPhase == MISS_TICKS) {
                    for (int index : new int[]{first, second}) {
                        Card card = cards.get(index);
                        card.up = false;
                        card.flipAt = ticks;
                    }
                    play(SoundEvents.BOOK_PAGE_TURN, 0.9f, 0.7f);
                }
                if (inPhase >= MISS_TICKS + FLIP_TICKS) {
                    first = -1;
                    second = -1;
                    setPhase(Phase.PICK_FIRST);
                }
            }
            case WON -> {
                if (inPhase < 60 && inPhase % 4 == 0) confetti(10);
            }
            default -> {
            }
        }

        int hovered = cardAt(mouseCanvasX, mouseCanvasY);
        for (int i = 0; i < cards.size(); i++) {
            Card card = cards.get(i);
            card.hoverBefore = card.hover;
            float target = i == hovered && pickable(i) ? 1.0f : 0.0f;
            card.hover += (target - card.hover) * 0.5f;
        }

        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            p.xBefore = p.x;
            p.yBefore = p.y;
            p.x += p.vx;
            p.y += p.vy;
            p.vy += p.gravity;
            p.vx *= 0.96f;
            if (--p.life <= 0) particles.remove(i);
        }
    }

    private void resolve() {
        Card a = cards.get(first);
        Card b = cards.get(second);
        if (a.scent.equals(b.scent)) {
            a.matched = true;
            b.matched = true;
            a.matchAt = ticks;
            b.matchAt = ticks;
            found++;
            lastMatched = a.scent.deviceName();
            AromaAffect.LOGGER.info("[match] pair found: {} ({}/{} in {} tries)", lastMatched, found, pairs, tries);
            play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.0f);
            play(SoundEvents.PLAYER_LEVELUP, 1.6f, 0.35f);
            sparks(first);
            sparks(second);
            first = -1;
            second = -1;
            setPhase(Phase.MATCH);
        } else {
            a.shakeAt = ticks;
            b.shakeAt = ticks;
            AromaAffect.LOGGER.info("[match] not a pair: {} / {}", a.scent.deviceName(), b.scent.deviceName());
            play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.8f);
            play(SoundEvents.VILLAGER_NO, 1.2f, 0.25f);
            setPhase(Phase.MISS);
        }
    }

    private void win() {
        wonAt = ticks;
        AromaAffect.LOGGER.info("[match] WON: {} pairs in {} tries, {} s", pairs, tries, seconds());
        play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.8f);
        confetti(40);
        setPhase(Phase.WON);
    }

    private boolean pickable(int index) {
        if (phase != Phase.PICK_FIRST && phase != Phase.PICK_SECOND) return false;
        Card card = cards.get(index);
        return !card.up && !card.matched;
    }

    private int seconds() {
        if (startedAt < 0) return 0;
        return ((wonAt >= 0 ? wonAt : ticks) - startedAt) / 20;
    }

    /** 3 stars for at most two misses, 2 for up to twice as many tries as pairs. */
    public int stars() {
        if (tries <= pairs + 2) return 3;
        if (tries <= pairs * 2) return 2;
        return 1;
    }

    // ── Particles ────────────────────────────────────────────────────────────

    /** Wisps rising from a card that is giving off its scent. */
    private void puffs(int index) {
        if (index < 0) return;
        float cx = cardX(index) + cardW / 2.0f;
        float cy = cardY(index) + 6;
        for (int i = 0; i < 3; i++) {
            int color = random.nextBoolean() ? 0xFFE7D4FF : 0xFFB98CF0;
            particles.add(new Particle(cx + (random.nextFloat() - 0.5f) * cardW * 0.6f, cy,
                    (random.nextFloat() - 0.5f) * 0.4f, -0.5f - random.nextFloat() * 0.4f,
                    8 + random.nextInt(5), color, 2, 0.0f));
        }
    }

    private void sparks(int index) {
        float cx = cardX(index) + cardW / 2.0f;
        float cy = cardY(index) + cardH / 2.0f;
        for (int i = 0; i < 16; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            float speed = 1.2f + random.nextFloat() * 2.0f;
            int color = random.nextInt(3) == 0 ? 0xFFFFFFFF : 0xFFFFD34D;
            particles.add(new Particle(cx, cy, (float) Math.cos(angle) * speed, (float) Math.sin(angle) * speed,
                    14 + random.nextInt(10), color, 2, 0.06f));
        }
    }

    private void confetti(int count) {
        int[] colors = {0xFF8E5CD9, 0xFFFFD34D, 0xFFFFFFFF, 0xFF4FD1C5, 0xFFFF6FA8};
        for (int i = 0; i < count; i++) {
            particles.add(new Particle(30 + random.nextFloat() * (CANVAS_W - 60), PANEL_TOP - 4,
                    (random.nextFloat() - 0.5f) * 1.6f, 0.5f + random.nextFloat() * 1.5f,
                    50 + random.nextInt(40), colors[random.nextInt(colors.length)], 2 + random.nextInt(2), 0.04f));
        }
    }

    // ── Layout ───────────────────────────────────────────────────────────────

    private int cardX(int index) {
        return gridX + (index % cols) * (cardW + GAP);
    }

    private int cardY(int index) {
        return gridY + (index / cols) * (cardH + ROW_GAP);
    }

    private int cardAt(int x, int y) {
        for (int i = 0; i < cards.size(); i++) {
            if (x >= cardX(i) && x < cardX(i) + cardW && y >= cardY(i) && y < cardY(i) + cardH) return i;
        }
        return -1;
    }

    @Override
    protected void init() {
        super.init();
        if (hudHiddenBefore == null && this.minecraft != null) {
            hudHiddenBefore = this.minecraft.options.hideGui;
            this.minecraft.options.hideGui = true;
        }
        if (!reserved) {
            reserved = true;
            ScentTriggerManager.getInstance().stop();
            ScentTriggerManager.getInstance().setExclusive(true);
        }
        scale = Math.min(this.width / (float) CANVAS_W, this.height / (float) CANVAS_H);
        offsetX = (this.width - CANVAS_W * scale) / 2.0f;
        offsetY = (this.height - CANVAS_H * scale) / 2.0f;

        int w = Math.round(150 * scale);
        int gap = Math.round(4 * scale);
        int x = Math.round(offsetX + (CANVAS_W * scale - (w * 2 + gap)) / 2.0f);
        int y = Math.round(offsetY + (PANEL_BOTTOM + 4) * scale);
        addRenderableWidget(Button.builder(Component.literal("< Back to the Room"), btn -> onClose())
                .bounds(x, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("New Game"), btn -> newGame())
                .bounds(x + w + gap, y, w, 20).build());
    }

    @Override
    public void removed() {
        super.removed();
        if (hudHiddenBefore != null && this.minecraft != null) {
            this.minecraft.options.hideGui = hudHiddenBefore;
            hudHiddenBefore = null;
        }
        if (reserved) {
            reserved = false;
            ScentTriggerManager.getInstance().setExclusive(false);
        }
        AromaAffect.LOGGER.info("[match] closed ({} of {} pairs, {} tries)", found, pairs, tries);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        int index = cardAt(canvasX(event.x()), canvasY(event.y()));
        if (index < 0) return false;
        if (!pick(index) && !cards.get(index).matched && !cards.get(index).up) {
            // Turned too soon: the card wobbles, so the click doesn't feel lost
            cards.get(index).shakeAt = ticks - MISS_TICKS / 2;
        }
        return true;
    }

    private int canvasX(double mouseX) {
        return (int) Math.floor((mouseX - offsetX) / scale);
    }

    private int canvasY(double mouseY) {
        return (int) Math.floor((mouseY - offsetY) / scale);
    }

    // ── Drawing ──────────────────────────────────────────────────────────────

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(-100, -100, this.width + 100, this.height + 100, 0xC0000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        mouseCanvasX = canvasX(mouseX);
        mouseCanvasY = canvasY(mouseY);
        float now = ticks + partialTick;

        g.pose().pushMatrix();
        g.pose().translate(offsetX, offsetY);
        g.pose().scale(scale, scale);

        drawHeader(g);
        panel(g, 24, PANEL_TOP, CANVAS_W - 24, PANEL_BOTTOM);
        drawStatus(g, now);
        for (int i = 0; i < cards.size(); i++) {
            drawCard(g, i, now, partialTick);
        }
        // Items are drawn after everything else of their layer, so what goes over the cards' blocks
        // (the sparks, the win box) starts a new layer
        g.nextStratum();
        if (phase == Phase.WON) drawWin(g, now);
        drawParticles(g, partialTick);

        g.pose().popMatrix();
    }

    private void drawHeader(GuiGraphics g) {
        int logoW = 64;
        int logoH = Math.round(logoW * OVR_TEX_H / (float) OVR_TEX_W);
        image(g, OVR_LOGO, (CANVAS_W - logoW) / 2.0f, 4, logoW, OVR_TEX_W, OVR_TEX_H);
        centered(g, "Aroma Match", CANVAS_W / 2.0f, 4 + logoH + 3, 1.5f, 0xFFFFFFFF, true);
        centered(g, "Find the pairs by smell alone", CANVAS_W / 2.0f, 4 + logoH + 18, 0.75f, 0xFFDDDDDD, false);

        int moodW = 42;
        float moodX = CANVAS_W - moodW - 8;
        centered(g, "Powered by", moodX + moodW / 2.0f, 6, 0.6f, 0xFFFFFFFF, false);
        image(g, MOOD_LOGO, moodX, 12, moodW, MOOD_TEX_W, MOOD_TEX_H);
    }

    private void drawStatus(GuiGraphics g, float now) {
        int y = PANEL_TOP + 6;
        text(g, "Pairs  " + found + " / " + pairs, 32, y, 0.85f, LABEL, false);
        String triesText = "Tries  " + tries;
        text(g, triesText, CANVAS_W - 32 - font.width(triesText) * 0.85f, y, 0.85f, LABEL, false);

        String prompt;
        int color = 0xFFFFFFFF;
        boolean mouse = false;
        int inPhase = (int) (now - phaseAt);
        switch (phase) {
            case DEALING -> prompt = "Shuffling the scents...";
            case PICK_FIRST -> {
                prompt = found == 0 && tries == 0 ? "Click a card to smell it!" : "Click a card to smell it";
                mouse = true;
            }
            case SMELL_FIRST, SMELL_SECOND -> {
                int left = Math.max(1, (smellTicks - inPhase + 19) / 20);
                prompt = "Smelling" + ".".repeat(1 + (inPhase / 6) % 3) + "  " + left + "s";
                color = 0xFFE7D4FF;
            }
            case PICK_SECOND -> {
                prompt = "Now find the card that smells the same";
                mouse = true;
            }
            case MATCH -> {
                prompt = "It's a match!  " + lastMatched;
                color = 0xFF7CFC7C;
            }
            case MISS -> {
                prompt = "Not a match. Remember them!";
                color = 0xFFFF7B7B;
            }
            default -> {
                prompt = "All pairs found!";
                color = 0xFFFFD34D;
            }
        }

        float size = 0.9f;
        int iconW = mouse ? 8 + 5 : 0;
        float w = iconW + font.width(prompt) * size;
        int bandX1 = Math.round(CANVAS_W / 2.0f - w / 2.0f) - 8;
        int bandX2 = Math.round(CANVAS_W / 2.0f + w / 2.0f) + 8;
        int bandY = y - 3;
        g.fill(bandX1, bandY, bandX2, bandY + 14, PURPLE);
        g.fill(bandX1 + 1, bandY + 1, bandX2 - 1, bandY + 13, 0xFF14081F);
        float textX = CANVAS_W / 2.0f - w / 2.0f;
        if (mouse) {
            int alpha = 0x90 + Math.round(0x6F * (0.5f + 0.5f * Mth.sin(now * 0.25f)));
            DemoAreaHintHud.drawMouse(g, (int) textX, bandY + 2, alpha);
        }
        text(g, prompt, textX + iconW, bandY + 4, size, color, true);
    }

    private void drawCard(GuiGraphics g, int index, float now, float partialTick) {
        Card card = cards.get(index);
        float x = cardX(index);
        float y = cardY(index);

        // Dealt one by one from the middle of the board
        float scaleX = 1.0f;
        float scaleY = 1.0f;
        if (phase == Phase.DEALING) {
            float p = Mth.clamp((now - phaseAt - index * DEAL_STAGGER) / DEAL_TICKS, 0.0f, 1.0f);
            if (p <= 0) return;
            float centerX = CANVAS_W / 2.0f - cardW / 2.0f;
            float centerY = (GRID_TOP + GRID_BOTTOM) / 2.0f - cardH / 2.0f;
            float move = 1 - (1 - p) * (1 - p);
            x = Mth.lerp(move, centerX, x);
            y = Mth.lerp(move, centerY, y);
            float s = backOut(p);
            scaleX *= s;
            scaleY *= s;
        }

        // Turned over: squeezed to an edge and opened on the other face
        boolean faceUp = card.up;
        float flip = Mth.clamp((now - card.flipAt) / FLIP_TICKS, 0.0f, 1.0f);
        if (flip < 1.0f) {
            scaleX *= Math.abs(Mth.cos(flip * Mth.PI));
            if (flip < 0.5f) faceUp = !card.up;
        }

        // A wrong pair shakes, a right one pops
        float shake = (now - card.shakeAt) / MISS_TICKS;
        if (shake >= 0 && shake < 1) x += Mth.sin((now - card.shakeAt) * 1.9f) * 3.0f * (1 - shake);
        float pop = (now - card.matchAt) / 10.0f;
        if (pop >= 0 && pop < 1) {
            float s = 1 + 0.08f * Mth.sin(pop * Mth.PI);
            scaleX *= s;
            scaleY *= s;
        }
        float hover = Mth.lerp(partialTick, card.hoverBefore, card.hover);
        y -= 2.5f * hover;

        g.pose().pushMatrix();
        g.pose().translate(x + cardW / 2.0f, y + cardH / 2.0f);
        g.pose().scale(Math.max(scaleX, 0.001f), Math.max(scaleY, 0.001f));
        g.pose().translate(-cardW / 2.0f, -cardH / 2.0f);

        // Shadow under a lifted card
        if (hover > 0.01f) {
            g.fill(2, cardH + 1, cardW - 1, cardH + 3, ((int) (0x50 * hover) << 24));
        }
        if (card.matched && !(flip < 0.5f)) {
            drawMatchedFace(g, card, now);
        } else if (faceUp) {
            drawSmellFace(g, index, card, now);
        } else {
            drawBack(g, card, hover);
        }
        g.pose().popMatrix();
    }

    private void drawBack(GuiGraphics g, Card card, float hover) {
        int w = cardW;
        int h = cardH;
        if (hover > 0.01f) {
            g.fill(-1, -1, w + 1, h + 1, (Math.round(0xFF * hover) << 24) | 0xFFFFFF);
        }
        g.fill(0, 0, w, h, 0xFF1E0B36);
        g.fillGradient(1, 1, w - 1, h - 1, 0xFF7A45C9, 0xFF3F1C74);
        g.fill(1, 1, w - 1, 2, 0x50FFFFFF);
        // A quiet dotted pattern, like the back of a playing card
        for (int py = 6; py < h - 4; py += 6) {
            for (int px = 5 + (py / 6 % 2) * 3; px < w - 4; px += 6) {
                g.fill(px, py, px + 1, py + 1, 0x28FFFFFF);
            }
        }
        // The emblem: three wisps over a question mark
        int cx = w / 2;
        int cy = h / 2;
        g.fill(cx - 10, cy - 12, cx + 10, cy + 12, 0x40000000);
        for (int k = -1; k <= 1; k++) {
            int wx = cx + k * 5;
            for (int j = 0; j < 4; j++) {
                int off = (j % 2 == 0) ? 0 : (k == 0 ? -1 : 1);
                g.fill(wx + off, cy - 10 + j * 2, wx + off + 1, cy - 9 + j * 2, 0xC0E7D4FF);
            }
        }
        centered(g, "?", cx + 0.5f, cy - 1, 1.6f, 0xFFFFFFFF, true);
        if (card.sniffed) {
            // Smelled before: a little dot, not what it smelled like
            g.fill(w - 7, 3, w - 3, 7, 0xFF2A0F4A);
            g.fill(w - 6, 4, w - 4, 6, 0xFFE7D4FF);
        }
    }

    private void drawSmellFace(GuiGraphics g, int index, Card card, float now) {
        int w = cardW;
        int h = cardH;
        boolean missing = phase == Phase.MISS && (index == first || index == second);
        g.fill(0, 0, w, h, missing ? 0xFFB03030 : 0xFF8E5CD9);
        g.fillGradient(1, 1, w - 1, h - 1, missing ? 0xFFFFE3E3 : 0xFFF7F0FF, missing ? 0xFFF2B8B8 : 0xFFD9C3F7);

        // Scent rising from the card: three wavy columns of puffs
        int cx = w / 2;
        int top = 6;
        int bottom = h - 18;
        int span = Math.max(1, bottom - top);
        for (int k = -1; k <= 1; k++) {
            for (int j = 0; j < 5; j++) {
                float rise = ((now * 1.1f + j * span / 5.0f + (k + 1) * 7) % span);
                float py = bottom - rise;
                float px = cx + k * 9 + Mth.sin(now * 0.22f + j * 0.9f + k * 1.7f) * 3.0f;
                int alpha = Math.round(0xD0 * Mth.clamp(rise / (span * 0.3f), 0, 1) * Mth.clamp((span - rise) / (span * 0.4f), 0, 1));
                int size = j % 2 == 0 ? 3 : 2;
                g.fill(Math.round(px), Math.round(py), Math.round(px) + size, Math.round(py) + size,
                        (alpha << 24) | (missing ? 0xC04848 : 0x7A45C9));
            }
        }

        boolean active = (phase == Phase.SMELL_FIRST && index == first) || (phase == Phase.SMELL_SECOND && index == second);
        if (active) {
            float p = Mth.clamp((now - phaseAt) / smellTicks, 0, 1);
            centered(g, "Smelling", w / 2.0f, h - 15, 0.6f, 0xFF3F1C74, false);
            g.fill(4, h - 7, w - 4, h - 4, 0xFF3F1C74);
            g.fill(5, h - 6, 5 + Math.round((w - 10) * p), h - 5, 0xFFFFD34D);
        } else if (missing) {
            centered(g, "No match", w / 2.0f, h - 12, 0.6f, 0xFF8A1C1C, false);
        } else {
            centered(g, "Sniffed", w / 2.0f, h - 12, 0.6f, 0xFF3F1C74, false);
        }
    }

    private void drawMatchedFace(GuiGraphics g, Card card, float now) {
        int w = cardW;
        int h = cardH;
        float glow = Mth.clamp(1 - (now - card.matchAt) / 24.0f, 0, 1);
        if (glow > 0) {
            int a = Math.round(0xA0 * glow);
            g.fill(-2, -2, w + 2, h + 2, (a << 24) | 0xFFD34D);
        }
        g.fill(0, 0, w, h, 0xFFB8860B);
        g.fillGradient(1, 1, w - 1, h - 1, 0xFFFFF6CF, 0xFFF5D774);
        g.fill(1, 1, w - 1, 2, 0x80FFFFFF);

        float iconScale = Math.min(2.0f, (w - 12) / 16.0f);
        float iconSize = 16 * iconScale;
        g.pose().pushMatrix();
        g.pose().translate(w / 2.0f - iconSize / 2.0f, 7);
        g.pose().scale(iconScale, iconScale);
        g.renderItem(new ItemStack(card.scent.icon()), 0, 0);
        g.pose().popMatrix();

        // The scent's name, on two lines when it doesn't fit on one
        String name = card.scent.deviceName();
        float size = 0.6f;
        List<String> lines = new ArrayList<>();
        if (font.width(name) * size <= w - 4 || !name.contains(" ")) {
            lines.add(name);
        } else {
            int cut = name.indexOf(' ');
            lines.add(name.substring(0, cut));
            lines.add(name.substring(cut + 1));
        }
        float lineY = h - 6 - lines.size() * 6;
        for (String line : lines) {
            centered(g, line, w / 2.0f, lineY, size, 0xFF5A3A00, false);
            lineY += 6;
        }
    }

    private void drawParticles(GuiGraphics g, float partialTick) {
        for (Particle p : particles) {
            float x = Mth.lerp(partialTick, p.xBefore, p.x);
            float y = Mth.lerp(partialTick, p.yBefore, p.y);
            float fade = Mth.clamp(p.life / (p.maxLife * 0.4f), 0, 1);
            int alpha = Math.round(((p.color >>> 24) & 0xFF) * fade);
            g.fill(Math.round(x), Math.round(y), Math.round(x) + p.size, Math.round(y) + p.size,
                    (alpha << 24) | (p.color & 0xFFFFFF));
        }
    }

    private void drawWin(GuiGraphics g, float now) {
        float p = Mth.clamp((now - phaseAt) / WIN_IN_TICKS, 0, 1);
        int dim = Math.round(0x90 * p);
        g.fill(25, PANEL_TOP + 20, CANVAS_W - 25, PANEL_BOTTOM - 1, dim << 24);

        float s = backOut(p);
        if (s <= 0.01f) return;
        int boxW = 250;
        int boxH = 112;
        float cx = CANVAS_W / 2.0f;
        float cy = (GRID_TOP + GRID_BOTTOM) / 2.0f;
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(s, s);
        g.pose().translate(-boxW / 2.0f, -boxH / 2.0f);

        g.fill(-2, -2, boxW + 2, boxH + 2, 0xFFFFD34D);
        g.fill(0, 0, boxW, boxH, PURPLE);
        g.fillGradient(1, 1, boxW - 1, boxH - 1, 0xFF2A1250, 0xFF14081F);

        centered(g, "All pairs found!", boxW / 2.0f, 9, 1.6f, 0xFFFFD34D, true);
        centered(g, pairs + " pairs in " + tries + " tries  ·  " + time(seconds()), boxW / 2.0f, 30, 0.8f, 0xFFFFFFFF, false);

        // Stars: nether stars, the ones not earned dimmed
        int stars = stars();
        for (int i = 0; i < 3; i++) {
            float bob = Mth.sin(now * 0.15f + i) * 1.5f;
            float sx = boxW / 2.0f - 42 + i * 30;
            float sy = 44 + (i == 1 ? -4 : 0) + bob;
            g.pose().pushMatrix();
            g.pose().translate(sx, sy);
            g.pose().scale(1.5f, 1.5f);
            g.renderItem(new ItemStack(Items.NETHER_STAR), 0, 0);
            g.pose().popMatrix();
        }
        g.nextStratum();
        for (int i = stars; i < 3; i++) {
            float sx = boxW / 2.0f - 42 + i * 30;
            float sy = 44 + (i == 1 ? -4 : 0) + Mth.sin(now * 0.15f + i) * 1.5f;
            g.fill(Math.round(sx), Math.round(sy), Math.round(sx) + 24, Math.round(sy) + 24, 0xC014081F);
        }
        String praise = stars == 3 ? "What a nose!" : stars == 2 ? "Great sniffing!" : "You got them all!";
        centered(g, praise, boxW / 2.0f, 76, 1.0f, 0xFFE7D4FF, true);
        centered(g, "Press New Game to play again", boxW / 2.0f, 94, 0.7f, 0xFFAAAAAA, false);
        g.pose().popMatrix();
    }

    private static String time(int seconds) {
        return (seconds / 60) + ":" + String.format("%02d", seconds % 60);
    }

    /** Overshoots a little before settling, like a card dropped on a table. */
    private static float backOut(float t) {
        float c1 = 1.70158f;
        float c3 = c1 + 1;
        float u = t - 1;
        return 1 + c3 * u * u * u + c1 * u * u;
    }

    private void play(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    // ── Drawing helpers, canvas coordinates ──────────────────────────────────

    private static void panel(GuiGraphics g, int x1, int y1, int x2, int y2) {
        g.fill(x1, y1, x2, y2, PANEL_DARK);
        g.fill(x1, y1, x2 - 1, y2 - 1, PANEL_LIGHT);
        g.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, PANEL);
    }

    private void text(GuiGraphics g, String text, float x, float y, float size, int color, boolean shadow) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size, size);
        g.drawString(this.font, text, 0, 0, color, shadow);
        g.pose().popMatrix();
    }

    private void centered(GuiGraphics g, String text, float centerX, float y, float size, int color, boolean shadow) {
        text(g, text, centerX - this.font.width(text) * size / 2.0f, y, size, color, shadow);
    }

    private static void image(GuiGraphics g, ResourceLocation texture, float x, float y, int width, int texW, int texH) {
        float s = width / (float) texW;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        g.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0f, 0.0f, texW, texH, texW, texH);
        g.pose().popMatrix();
    }

    // ── For the test bot (DemoMatchCheck) ────────────────────────────────────

    public int cardCount() {
        return cards.size();
    }

    public boolean canPick() {
        return phase == Phase.PICK_FIRST || phase == Phase.PICK_SECOND;
    }

    public boolean isUp(int index) {
        return cards.get(index).up;
    }

    public boolean isMatched(int index) {
        return cards.get(index).matched;
    }

    /** The card's scent. Only to check what the device played; the bot plays by what it smelled. */
    public String scentOf(int index) {
        return cards.get(index).scent.deviceName();
    }

    public String lastEmitted() {
        return lastEmitted;
    }

    public int flips() {
        return flips;
    }

    public int pairsFound() {
        return found;
    }

    public int pairs() {
        return pairs;
    }

    public int tries() {
        return tries;
    }

    public boolean won() {
        return phase == Phase.WON;
    }

    public String phaseName() {
        return phase.name();
    }

    /** Where a card is on the screen, for a click like a player's. */
    public double[] cardCenterOnScreen(int index) {
        return new double[]{offsetX + (cardX(index) + cardW / 2.0) * scale, offsetY + (cardY(index) + cardH / 2.0) * scale};
    }
}
