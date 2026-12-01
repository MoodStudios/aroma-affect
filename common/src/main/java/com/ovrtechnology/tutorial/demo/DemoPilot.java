package com.ovrtechnology.tutorial.demo;

import com.ovrtechnology.AromaAffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Drives the local player the way a person would, for screen recordings: walks paths found over
 * the blocks around it with the movement keys (sprinting on long stretches, jumping up steps,
 * opening doors on the way), turns the camera smoothly and right clicks what the crosshair is on.
 * Client side only.
 */
final class DemoPilot {

    private static final Set<Block> AVOID = Set.of(Blocks.FIRE, Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE, Blocks.LAVA,
            Blocks.CACTUS, Blocks.SWEET_BERRY_BUSH, Blocks.POWDER_SNOW, Blocks.MAGMA_BLOCK);
    private static final int MAX_EXPANSIONS = 40000;

    private List<BlockPos> path = List.of();
    private int index = 0;
    private Supplier<Vec3> target;
    private double reach;
    private Vec3 lastPos = Vec3.ZERO;
    private int stillTicks = 0;
    private int repaths = 0;
    private int doorWait = 0;

    // ── Walking ─────────────────────────────────────────────────────────────

    /** Starts walking to somewhere the target is within {@code reach} of the eyes. */
    void walkTo(Supplier<Vec3> target, double reach) {
        this.target = target;
        this.reach = reach;
        this.repaths = 0;
        this.stillTicks = 0;
        plan();
    }

    private void plan() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || target == null) return;
        BlockPos start = player.blockPosition();
        if (!standable(mc.level, start) && standable(mc.level, start.above())) start = start.above();
        path = findPath(mc.level, start, target.get(), reach);
        index = 0;
        if (path.isEmpty()) {
            AromaAffect.LOGGER.warn("[pilot] no path from {} to {}", start.toShortString(), target.get());
        }
    }

    /** One tick of walking. @return true once there */
    boolean tickWalk() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return false;
        Vec3 goal = target.get();
        if (player.getEyePosition().distanceTo(goal) <= reach && player.onGround()) {
            release();
            return true;
        }
        if (path.isEmpty() || index >= path.size()) {
            // Moving targets (a cat, a horse) need a new path once the old one is used up
            if (++repaths > 12) {
                release();
                return true;
            }
            plan();
            if (path.isEmpty()) {
                release();
                return true;
            }
        }

        Vec3 pos = player.position();
        while (index < path.size() && horizontal(pos, center(path.get(index))) < 0.55
                && Math.abs(pos.y - path.get(index).getY()) < 1.2) {
            index++;
        }
        if (index >= path.size()) return false;

        // A closed door ahead: stop, look at it and open it
        if (doorWait > 0) {
            doorWait--;
            return false;
        }
        for (int k = index; k < Math.min(path.size(), index + 2); k++) {
            BlockPos cell = path.get(k);
            BlockState state = mc.level.getBlockState(cell);
            boolean door = state.getBlock() instanceof DoorBlock && !state.getValue(DoorBlock.OPEN);
            boolean gate = state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN);
            if ((door || gate) && horizontal(pos, center(cell)) < 2.6) {
                release();
                if (aimAt(Vec3.atCenterOf(cell), 20.0f)) {
                    useOn(new BlockHitResult(Vec3.atCenterOf(cell), Direction.UP, cell, false));
                    doorWait = 8;
                }
                return false;
            }
        }

        // Aim a little ahead so corners are cut the way people do
        Vec3 next = center(path.get(index));
        if (index + 1 < path.size() && horizontal(pos, next) < 1.2) {
            next = next.add(center(path.get(index + 1))).scale(0.5);
        }
        float desired = yawTo(pos, next);
        float delta = Mth.wrapDegrees(desired - player.getYRot());
        turn(player, delta * 0.3f, 14.0f, (8.0f - player.getXRot()) * 0.15f);

        boolean go = Math.abs(delta) < 55.0f;
        mc.options.keyUp.setDown(go);
        int left = path.size() - index;
        mc.options.keySprint.setDown(go && left > 8 && Math.abs(delta) < 20.0f && !player.isInWater());
        BlockPos cell = path.get(index);
        boolean up = cell.getY() > Math.floor(pos.y + 0.01) && horizontal(pos, center(cell)) < 1.6;
        mc.options.keyJump.setDown(up || (player.horizontalCollision && player.onGround()) || player.isInWater());

        // Stuck: try again from here, and as a last resort hop to the next cell
        if (pos.distanceTo(lastPos) < 0.02) stillTicks++;
        else stillTicks = 0;
        lastPos = pos;
        if (stillTicks > 30) {
            stillTicks = 0;
            if (++repaths > 6) {
                AromaAffect.LOGGER.warn("[pilot] stuck at {}, hopping ahead", player.blockPosition().toShortString());
                BlockPos hop = path.get(Math.min(path.size() - 1, index + 1));
                DemoWalkaroundCheck.onServer(mc.getSingleplayerServer(), sp ->
                        sp.teleportTo(hop.getX() + 0.5, hop.getY(), hop.getZ() + 0.5));
                repaths = 0;
            } else {
                plan();
            }
        }
        return false;
    }

    static void release() {
        Minecraft mc = Minecraft.getInstance();
        mc.options.keyUp.setDown(false);
        mc.options.keySprint.setDown(false);
        mc.options.keyJump.setDown(false);
    }

    // ── Looking and clicking ────────────────────────────────────────────────

    /** Turns the camera toward a point, a little each tick. @return true once looking at it */
    static boolean aimAt(Vec3 point, float maxStep) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;
        Vec3 eye = player.getEyePosition();
        Vec3 d = point.subtract(eye);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0f;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        float dy = Mth.wrapDegrees(yaw - player.getYRot());
        float dp = pitch - player.getXRot();
        turn(player, dy * 0.3f, maxStep, Mth.clamp(dp * 0.3f, -maxStep, maxStep));
        return Math.abs(dy) < 2.0f && Math.abs(dp) < 2.0f;
    }

    private static void turn(LocalPlayer player, float yawStep, float maxYaw, float pitchStep) {
        float yaw = player.getYRot() + Mth.clamp(yawStep, -maxYaw, maxYaw);
        float pitch = Mth.clamp(player.getXRot() + pitchStep, -60.0f, 70.0f);
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.setYHeadRot(yaw);
    }

    /** A right click on whatever the crosshair is on, as the use key does. @return what it was */
    static HitResult rightClick() {
        Minecraft mc = Minecraft.getInstance();
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult entityHit) {
            InteractionResult result = mc.gameMode.interact(mc.player, entityHit.getEntity(), InteractionHand.MAIN_HAND);
            if (result.consumesAction()) mc.player.swing(InteractionHand.MAIN_HAND);
        } else if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            useOn(blockHit);
        } else {
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        }
        return hit;
    }

    private static void useOn(BlockHitResult hit) {
        Minecraft mc = Minecraft.getInstance();
        InteractionResult result = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
        if (result instanceof InteractionResult.Success success && success.swingSource() == InteractionResult.SwingSource.CLIENT) {
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
    }

    static Vec3 aimPoint(Entity entity) {
        return entity.getBoundingBox().getCenter().add(0, entity.getBbHeight() * 0.15, 0);
    }

    // ── Path finding ────────────────────────────────────────────────────────

    private record Node(BlockPos pos, double g, double f) {
    }

    private static List<BlockPos> findPath(Level level, BlockPos start, Vec3 goal, double reach) {
        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.f, b.f));
        Map<BlockPos, Double> best = new HashMap<>();
        Map<BlockPos, BlockPos> parent = new HashMap<>();
        open.add(new Node(start, 0, goal.distanceTo(Vec3.atBottomCenterOf(start))));
        best.put(start, 0.0);
        BlockPos closest = start;
        double closestDist = Double.MAX_VALUE;
        int expansions = 0;
        while (!open.isEmpty() && expansions++ < MAX_EXPANSIONS) {
            Node node = open.poll();
            if (node.g > best.getOrDefault(node.pos, Double.MAX_VALUE)) continue;
            Vec3 eye = Vec3.atBottomCenterOf(node.pos).add(0, 1.62, 0);
            double dist = eye.distanceTo(goal);
            if (dist < closestDist) {
                closestDist = dist;
                closest = node.pos;
            }
            if (dist <= reach - 0.3 && dist >= 1.0) return trace(parent, node.pos);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    BlockPos next = step(level, node.pos, dx, dz);
                    if (next == null) continue;
                    double cost = (dx != 0 && dz != 0 ? 1.414 : 1.0)
                            + (next.getY() > node.pos.getY() ? 0.6 : 0.0)
                            + (level.getFluidState(next).isEmpty() ? 0.0 : 4.0)
                            + (isDoor(level.getBlockState(next)) ? 1.0 : 0.0);
                    double g = node.g + cost;
                    if (g < best.getOrDefault(next, Double.MAX_VALUE)) {
                        best.put(next, g);
                        parent.put(next, node.pos);
                        double h = Vec3.atBottomCenterOf(next).add(0, 1.62, 0).distanceTo(goal);
                        open.add(new Node(next, g, g + h));
                    }
                }
            }
        }
        AromaAffect.LOGGER.warn("[pilot] no full path, going as close as possible ({} blocks short)", (int) closestDist);
        return trace(parent, closest);
    }

    private static List<BlockPos> trace(Map<BlockPos, BlockPos> parent, BlockPos end) {
        List<BlockPos> result = new ArrayList<>();
        for (BlockPos at = end; at != null; at = parent.get(at)) result.add(at);
        Collections.reverse(result);
        return result;
    }

    /** Where a step from {@code from} toward dx/dz lands, or null when there is no way through. */
    private static BlockPos step(Level level, BlockPos from, int dx, int dz) {
        if (dx != 0 && dz != 0) {
            // No cutting through corners
            if (!clear(level, from.offset(dx, 0, 0)) || !clear(level, from.offset(0, 0, dz))) return null;
        }
        BlockPos flat = from.offset(dx, 0, dz);
        if (standable(level, flat)) return flat;
        BlockPos up = flat.above();
        if (dx != 0 && dz != 0) return null;
        if (standable(level, up) && passable(level, from.above(2))) return up;
        if (!clear(level, flat)) return null;
        for (int drop = 1; drop <= 3; drop++) {
            BlockPos down = flat.below(drop);
            if (standable(level, down)) return down;
            if (!passable(level, down)) return null;
        }
        return null;
    }

    private static boolean clear(Level level, BlockPos feet) {
        return passable(level, feet) && passable(level, feet.above());
    }

    static boolean standable(Level level, BlockPos feet) {
        if (!clear(level, feet)) return false;
        BlockState below = level.getBlockState(feet.below());
        if (AVOID.contains(below.getBlock()) || AVOID.contains(level.getBlockState(feet).getBlock())) return false;
        VoxelShape shape = below.getCollisionShape(level, feet.below());
        if (shape.isEmpty()) {
            // Carpet or snow on the floor of this cell
            VoxelShape here = level.getBlockState(feet).getCollisionShape(level, feet);
            return !here.isEmpty();
        }
        // Not on top of fences and walls
        return shape.max(Direction.Axis.Y) <= 1.0;
    }

    private static boolean passable(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (AVOID.contains(state.getBlock())) return false;
        if (isDoor(state)) return true;
        if (!level.getFluidState(pos).isEmpty() && !state.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) return false;
        VoxelShape shape = state.getCollisionShape(level, pos);
        return shape.isEmpty() || shape.max(Direction.Axis.Y) <= 0.2;
    }

    private static boolean isDoor(BlockState state) {
        return state.getBlock() instanceof DoorBlock || state.getBlock() instanceof FenceGateBlock;
    }

    private static Vec3 center(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static float yawTo(Vec3 from, Vec3 to) {
        return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0f;
    }
}
