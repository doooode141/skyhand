package dev.godcraftisles.tools;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side edit pipeline shared by the Architect, Shaper and Undo tools.
 *
 * Every operation is planned before it is applied. The complete plan is checked
 * for permissions, loaded chunks, world bounds, block entities and protected
 * blocks before the first block is changed.
 */
public final class GodcraftEditEngine {
    public static final int MAX_BLOCK_EDITS = 4096;
    private static final int MAX_UNDO_OPERATIONS = 4;
    private static final int MAX_HISTORY_PLAYERS = 32;
    private static final int MAX_TRACKED_MODE_PLAYERS = 128;
    private static final int MAX_UNDO_BLOCKS_PER_PLAYER = 4096;
    private static final int SHAPER_RADIUS = 6;

    private static final ArchitectMode[] ARCHITECT_MODES = ArchitectMode.values();
    private static final ShaperMode[] SHAPER_MODES = ShaperMode.values();
    private static final Map<UUID, Integer> architectModes = new LinkedHashMap<>();
    private static final Map<UUID, Integer> shaperModes = new LinkedHashMap<>();
    // Insertion order is used as a small LRU so idle players do not retain history forever.
    private static final Map<UUID, Deque<UndoEntry>> undoHistory = new LinkedHashMap<>();

    private GodcraftEditEngine() { }

    private enum ArchitectMode { PLATFORM, BRIDGE, WALL }
    private enum ShaperMode { SMOOTH, FLATTEN, RAISE, LOWER }

    private record Delta(BlockPos position, BlockState before, BlockState after) { }
    private record UndoEntry(WeakReference<ServerLevel> level, List<Delta> deltas) { }

    private static final class EditPlan {
        private final LinkedHashMap<BlockPos, BlockState> edits = new LinkedHashMap<>();
        private boolean blocked;

        void block() { blocked = true; }
        boolean isBlocked() { return blocked; }

        void put(BlockPos position, BlockState state) {
            edits.put(position.immutable(), state);
        }

        int size() {
            return edits.size();
        }
    }

    /** Sneak-use cycles PLATFORM -> BRIDGE -> WALL. */
    public static String cycleArchitectMode(ServerPlayer player) {
        int next = (architectModes.getOrDefault(player.getUUID(), 0) + 1) % ARCHITECT_MODES.length;
        rememberMode(architectModes, player.getUUID(), next);
        return switch (ARCHITECT_MODES[next]) {
            case PLATFORM -> "Platform";
            case BRIDGE -> "Bridge";
            case WALL -> "Wall";
        };
    }

    /** Sneak-use cycles SMOOTH -> FLATTEN -> RAISE -> LOWER. */
    public static String cycleShaperMode(ServerPlayer player) {
        int next = (shaperModes.getOrDefault(player.getUUID(), 0) + 1) % SHAPER_MODES.length;
        rememberMode(shaperModes, player.getUUID(), next);
        return switch (SHAPER_MODES[next]) {
            case SMOOTH -> "Smooth";
            case FLATTEN -> "Flatten";
            case RAISE -> "Raise";
            case LOWER -> "Lower";
        };
    }

    public static int buildArchitect(ServerLevel level, ServerPlayer player, BlockPos clicked) {
        EditPlan plan = new EditPlan();
        ArchitectMode mode = ARCHITECT_MODES[architectModes.getOrDefault(player.getUUID(), 0)];
        BlockState material = selectedMaterial(player);

        Direction facing = player.getDirection();
        if (facing.getAxis() == Direction.Axis.Y) facing = Direction.NORTH;
        Direction side = facing.getClockWise();

        switch (mode) {
            case PLATFORM -> {
                for (int x = -4; x <= 4; x++) {
                    for (int z = -4; z <= 4; z++) {
                        boolean edge = Math.abs(x) == 4 || Math.abs(z) == 4;
                        BlockState state = edge ? Blocks.POLISHED_ANDESITE.defaultBlockState() : material;
                        addIfEmpty(level, plan, clicked.offset(x, 1, z), state);
                    }
                }
            }
            case BRIDGE -> {
                for (int length = 1; length <= 17; length++) {
                    for (int width = -1; width <= 1; width++) {
                        int x = facing.getStepX() * length + side.getStepX() * width;
                        int z = facing.getStepZ() * length + side.getStepZ() * width;
                        BlockState state = Math.abs(width) == 1
                                ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                                : material;
                        addIfEmpty(level, plan, clicked.offset(x, 1, z), state);
                    }
                }
            }
            case WALL -> {
                BlockPos wallBase = clicked.relative(facing);
                for (int width = -4; width <= 4; width++) {
                    for (int height = 1; height <= 5; height++) {
                        int x = side.getStepX() * width;
                        int z = side.getStepZ() * width;
                        BlockState state = height == 5 || Math.abs(width) == 4
                                ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                                : material;
                        addIfEmpty(level, plan, wallBase.offset(x, height, z), state);
                    }
                }
            }
        }
        // Architect structures are placed in open air, so reject materials that cannot
        // survive at every planned position before the shared edit engine starts.
        for (Map.Entry<BlockPos, BlockState> edit : plan.edits.entrySet()) {
            if (!edit.getValue().canSurvive(level, edit.getKey())) return -1;
        }
        return apply(level, player, plan);
    }

    public static int shapeTerrain(ServerLevel level, ServerPlayer player, BlockPos clicked) {
        int centerX = clicked.getX();
        int centerZ = clicked.getZ();
        int centerY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centerX, centerZ) - 1;
        BlockPos centerPos = new BlockPos(centerX, centerY, centerZ);
        if (!level.hasChunkAt(centerPos) || !isNaturalBlock(level.getBlockState(centerPos))) return 0;

        ShaperMode mode = SHAPER_MODES[shaperModes.getOrDefault(player.getUUID(), 0)];
        EditPlan plan = new EditPlan();

        for (int dx = -SHAPER_RADIUS; dx <= SHAPER_RADIUS; dx++) {
            for (int dz = -SHAPER_RADIUS; dz <= SHAPER_RADIUS; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > SHAPER_RADIUS) continue;

                int x = centerX + dx;
                int z = centerZ + dz;
                BlockPos columnProbe = new BlockPos(x, centerY, z);
                if (!level.hasChunkAt(columnProbe)) continue;

                int currentY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                BlockPos currentTop = new BlockPos(x, currentY, z);
                if (!isNaturalBlock(level.getBlockState(currentTop))) continue;

                double falloff = smoothstep(distance / SHAPER_RADIUS);
                int targetY = switch (mode) {
                    case SMOOTH -> {
                        int average = averageNeighborHeight(level, x, z, currentY);
                        yield (int) Math.round(currentY + (average - currentY) * 0.8 * (1.0 - falloff));
                    }
                    case FLATTEN -> (int) Math.round(centerY + (currentY - centerY) * falloff);
                    case RAISE -> currentY + (int) Math.round(3.0 * (1.0 - falloff));
                    case LOWER -> currentY - (int) Math.round(3.0 * (1.0 - falloff));
                };

                targetY = Math.max(currentY - 3, Math.min(currentY + 3, targetY));
                if (targetY == currentY) continue;
                // Lowering must land on real natural terrain, not an underground cave-air pocket.
                if (targetY < currentY
                        && !isNaturalBlock(level.getBlockState(new BlockPos(x, targetY, z)))) continue;
                if (!columnIsSafe(level, player, x, z, currentY, targetY)) continue;

                BlockState surface = level.getBlockState(currentTop);
                if (targetY < currentY) {
                    for (int y = currentY; y > targetY; y--) {
                        plan.put(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                } else {
                    for (int y = currentY + 1; y < targetY; y++) {
                        BlockState filler = y >= targetY - 2
                                ? (surface.is(Blocks.SAND) || surface.is(Blocks.RED_SAND)
                                    ? surface : Blocks.DIRT.defaultBlockState())
                                : Blocks.STONE.defaultBlockState();
                        plan.put(new BlockPos(x, y, z), filler);
                    }
                }
                plan.put(new BlockPos(x, targetY, z), surface);
            }
        }

        int plannedColumns = countChangedColumns(level, plan);
        int changedBlocks = apply(level, player, plan);
        return changedBlocks < 0 ? changedBlocks : (changedBlocks == 0 ? 0 : plannedColumns);
    }

    /** Applies a bounded, prevalidated nature/lighting plan and records it for Undo. */
    public static int applyNaturePlan(ServerLevel level, ServerPlayer player,
                                      Map<BlockPos, BlockState> requested) {
        if (requested == null || requested.isEmpty()) return 0;
        if (requested.size() > 25) return -1;

        EditPlan plan = new EditPlan();
        for (Map.Entry<BlockPos, BlockState> edit : requested.entrySet()) {
            BlockPos pos = edit.getKey();
            BlockState state = edit.getValue();
            if (pos == null || state == null || !isEditablePosition(level, player, pos)) {
                return -1;
            }
            BlockState before = level.getBlockState(pos);
            if (!before.isAir() || before.hasBlockEntity()
                    || state.hasBlockEntity() || !state.canSurvive(level, pos)) {
                return -1;
            }
            plan.put(pos, state);
        }
        return apply(level, player, plan);
    }

    /**
     * Restores the most recent operation without overwriting later player changes.
     * Unloaded or temporarily protected positions remain queued for a later retry.
     *
     * Return values: positive = blocks restored, 0 = no history, -1 = different
     * world, -2 = retry after loading or obtaining permission for remaining positions,
     * -3 = the operation is stale because all of its blocks were changed later.
     */
    public static int undoLast(ServerLevel level, ServerPlayer player) {
        UUID playerId = player.getUUID();
        Deque<UndoEntry> history = undoHistory.get(playerId);
        if (history == null || history.isEmpty()) return 0;

        UndoEntry entry = history.peekLast();
        if (entry.level().get() != level) return -1;

        int restored = 0;
        List<Delta> pending = new ArrayList<>();
        List<Delta> reverse = new ArrayList<>(entry.deltas());
        for (int i = reverse.size() - 1; i >= 0; i--) {
            Delta delta = reverse.get(i);
            BlockPos pos = delta.position();

            // Do not load chunks just to undo; retain this delta for a later attempt.
            if (!level.hasChunkAt(pos)
                    || pos.getY() < level.getMinY()
                    || pos.getY() >= level.getMaxY()
                    || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.mayInteract(player, pos)) {
                pending.add(delta);
                continue;
            }

            BlockState current = level.getBlockState(pos);
            // A later edit owns this position now. Never overwrite it and never retry it.
            if (!current.equals(delta.after())) continue;
            if (level.getBlockEntity(pos) != null || delta.before().hasBlockEntity()) {
                pending.add(delta);
                continue;
            }

            level.setBlockAndUpdate(pos, delta.before());
            if (level.getBlockState(pos).equals(delta.before())) {
                restored++;
            } else {
                pending.add(delta);
            }
        }

        history.removeLast();
        if (!pending.isEmpty()) {
            // The loop collected reverse order; restore the original edit order for future undo.
            java.util.Collections.reverse(pending);
            history.addLast(new UndoEntry(entry.level(), List.copyOf(pending)));
        }

        if (history.isEmpty()) {
            undoHistory.remove(playerId);
        } else {
            // Refresh this player's position in the bounded history LRU.
            undoHistory.remove(playerId);
            undoHistory.put(playerId, history);
        }

        if (restored == 0 && !pending.isEmpty()) return -2;
        if (restored == 0) return -3;
        return restored;
    }

    private static void rememberMode(Map<UUID, Integer> modes, UUID playerId, int mode) {
        modes.remove(playerId);
        modes.put(playerId, mode);
        while (modes.size() > MAX_TRACKED_MODE_PLAYERS) {
            UUID oldestTrackedPlayer = modes.keySet().iterator().next();
            modes.remove(oldestTrackedPlayer);
        }
    }

    private static BlockState selectedMaterial(ServerPlayer player) {
        ItemStack offhand = player.getOffhandItem();
        Block selected = Block.byItem(offhand.getItem());
        if (selected == Blocks.AIR) return Blocks.STONE_BRICKS.defaultBlockState();
        BlockState state = selected.defaultBlockState();
        // Unsupported and gravity-driven blocks are poor structure materials: they
        // can vanish, fall away, or invalidate the Undo snapshot immediately.
        if (state.hasBlockEntity() || selected instanceof FallingBlock
                || !state.getFluidState().isEmpty()) {
            return Blocks.STONE_BRICKS.defaultBlockState();
        }
        return state;
    }

    private static void addIfEmpty(ServerLevel level, EditPlan plan, BlockPos pos, BlockState state) {
        if (plan.size() >= MAX_BLOCK_EDITS || !level.hasChunkAt(pos)) {
            plan.block();
            return;
        }
        if (level.getBlockState(pos).isAir()) {
            plan.put(pos, state);
        } else {
            // Never leave a partially-built platform, bridge or wall.
            plan.block();
        }
    }

    private static int averageNeighborHeight(ServerLevel level, int x, int z, int fallback) {
        int total = 0;
        int count = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos probe = new BlockPos(x + dx, level.getMinY(), z + dz);
                if (!level.hasChunkAt(probe)) continue;
                int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz) - 1;
                if (isNaturalBlock(level.getBlockState(new BlockPos(x + dx, height, z + dz)))) {
                    total += height;
                    count++;
                }
            }
        }
        return count == 0 ? fallback : Math.round((float) total / count);
    }

    private static boolean columnIsSafe(ServerLevel level, ServerPlayer player,
                                         int x, int z, int fromY, int toY) {
        int low = Math.min(fromY, toY);
        int high = Math.max(fromY, toY);
        for (int y = low; y <= high; y++) {
            BlockPos pos = new BlockPos(x, y, z);
            if (!level.hasChunkAt(pos)
                    || !level.getWorldBorder().isWithinBounds(pos)
                    || y < level.getMinY()
                    || y >= level.getMaxY()
                    || !level.mayInteract(player, pos)
                    || level.getBlockEntity(pos) != null) {
                return false;
            }
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !isNaturalBlock(state)) return false;
            if (state.hasBlockEntity()) return false;
        }
        return true;
    }

    private static int apply(ServerLevel level, ServerPlayer player, EditPlan plan) {
        if (plan.isBlocked()) return -1;
        if (plan.size() == 0) return 0;
        if (plan.size() > MAX_BLOCK_EDITS) return -1;

        // Snapshot and validate the complete edit before changing any block.
        List<Delta> deltas = new ArrayList<>(plan.size());
        for (Map.Entry<BlockPos, BlockState> edit : plan.edits.entrySet()) {
            BlockPos pos = edit.getKey();
            BlockState after = edit.getValue();
            if (after == null || !isEditablePosition(level, player, pos)) return -1;

            BlockState before = level.getBlockState(pos);
            if (before.hasBlockEntity() || after.hasBlockEntity()
                    || (!before.isAir() && !isNaturalBlock(before))) {
                return -1;
            }
            if (!before.equals(after)) deltas.add(new Delta(pos.immutable(), before, after));
        }

        if (deltas.isEmpty()) return 0;
        List<Delta> applied = new ArrayList<>(deltas.size());
        for (Delta delta : deltas) {
            BlockPos pos = delta.position();
            // Re-check immediately before each write: earlier neighbor updates may have
            // changed a later target after the initial plan validation.
            if (!isEditablePosition(level, player, pos)
                    || !level.getBlockState(pos).equals(delta.before())
                    || !delta.after().canSurvive(level, pos)) {
                rollback(level, applied);
                return -1;
            }

            level.setBlockAndUpdate(pos, delta.after());
            if (!level.getBlockState(pos).equals(delta.after())) {
                rollback(level, applied);
                return -1;
            }
            applied.add(delta);
        }

        // Neighbor updates from the final write must not silently invalidate earlier edits.
        for (Delta delta : applied) {
            if (!level.hasChunkAt(delta.position())
                    || !level.getBlockState(delta.position()).equals(delta.after())) {
                rollback(level, applied);
                return -1;
            }
        }

        UUID playerId = player.getUUID();
        Deque<UndoEntry> history = undoHistory.remove(playerId);
        if (history == null) history = new ArrayDeque<>();
        // Never let an undo entry from a previous single-player world/server leak into this world.
        history.removeIf(entry -> entry.level().get() != level);
        history.addLast(new UndoEntry(new WeakReference<>(level), List.copyOf(applied)));
        trimHistory(history);
        undoHistory.put(playerId, history);

        while (undoHistory.size() > MAX_HISTORY_PLAYERS) {
            UUID oldestTrackedPlayer = undoHistory.keySet().iterator().next();
            undoHistory.remove(oldestTrackedPlayer);
        }
        return applied.size();
    }

    private static boolean isEditablePosition(ServerLevel level, ServerPlayer player, BlockPos pos) {
        return level.hasChunkAt(pos)
                && pos.getY() >= level.getMinY()
                && pos.getY() < level.getMaxY()
                && level.getWorldBorder().isWithinBounds(pos)
                && level.mayInteract(player, pos)
                && level.getBlockEntity(pos) == null;
    }

    /** Best-effort rollback that never overwrites a state changed by another update. */
    private static void rollback(ServerLevel level, List<Delta> applied) {
        for (int i = applied.size() - 1; i >= 0; i--) {
            Delta delta = applied.get(i);
            BlockPos pos = delta.position();
            if (level.hasChunkAt(pos)
                    && level.getBlockState(pos).equals(delta.after())
                    && level.getBlockEntity(pos) == null) {
                level.setBlockAndUpdate(pos, delta.before());
            }
        }
    }

    private static void trimHistory(Deque<UndoEntry> history) {
        int retainedBlocks = history.stream().mapToInt(entry -> entry.deltas().size()).sum();
        while (history.size() > MAX_UNDO_OPERATIONS
                || retainedBlocks > MAX_UNDO_BLOCKS_PER_PLAYER) {
            retainedBlocks -= history.removeFirst().deltas().size();
        }
    }

    private static int countChangedColumns(ServerLevel level, EditPlan plan) {
        return (int) plan.edits.entrySet().stream()
                .filter(edit -> !level.getBlockState(edit.getKey()).equals(edit.getValue()))
                .map(edit -> edit.getKey().getX() + "," + edit.getKey().getZ())
                .distinct()
                .count();
    }

    private static double smoothstep(double value) {
        double t = Math.max(0.0, Math.min(1.0, value));
        return t * t * (3.0 - 2.0 * t);
    }

    private static boolean isNaturalBlock(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.ROOTED_DIRT)
                || state.is(Blocks.PODZOL)
                || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.SAND)
                || state.is(Blocks.RED_SAND)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.STONE)
                || state.is(Blocks.ANDESITE)
                || state.is(Blocks.DIORITE)
                || state.is(Blocks.GRANITE)
                || state.is(Blocks.TERRACOTTA)
                || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.MUD)
                || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.TUFF);
    }
}
