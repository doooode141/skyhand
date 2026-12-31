package dev.godcraftisles.tools;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Safe, bounded nature and lighting presets for the Godcraft Isles utility wands. */
public final class GodcraftNatureTools {
    private static final int MAX_GROVE_PLACEMENTS = 25;
    private static final int MAX_LIGHT_PLACEMENTS = 9;
    private static final int MAX_TRACKED_PLAYERS = 128;
    private static final Map<UUID, Integer> groveModes = new LinkedHashMap<>();
    private static final Map<UUID, Integer> lightModes = new LinkedHashMap<>();

    private GodcraftNatureTools() { }

    public static String cycleGroveMode(ServerPlayer player) {
        int next = (groveModes.getOrDefault(player.getUUID(), 0) + 1) % 5;
        remember(groveModes, player.getUUID(), next);
        return switch (next) {
            case 0 -> "Oak Grove";
            case 1 -> "Birch Grove";
            case 2 -> "Spruce Grove";
            case 3 -> "Jungle Grove";
            default -> "Cherry Grove";
        };
    }

    public static String cycleLightMode(ServerPlayer player) {
        int next = (lightModes.getOrDefault(player.getUUID(), 0) + 1) % 4;
        remember(lightModes, player.getUUID(), next);
        return switch (next) {
            case 0 -> "Lantern";
            case 1 -> "Sea Lantern";
            case 2 -> "Shroomlight";
            default -> "Glowstone";
        };
    }

    public static int plantGrove(ServerLevel level, ServerPlayer player, BlockPos clicked) {
        Block sapling = switch (groveModes.getOrDefault(player.getUUID(), 0)) {
            case 1 -> Blocks.BIRCH_SAPLING;
            case 2 -> Blocks.SPRUCE_SAPLING;
            case 3 -> Blocks.JUNGLE_SAPLING;
            case 4 -> Blocks.CHERRY_SAPLING;
            default -> Blocks.OAK_SAPLING;
        };
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        // Five-by-five trees, four blocks apart, leave room for different tree shapes to grow.
        for (int x = -8; x <= 8; x += 4) {
            for (int z = -8; z <= 8; z += 4) {
                int px = clicked.getX() + x;
                int pz = clicked.getZ() + z;
                // Check the column is already loaded before asking the heightmap for its surface.
                if (!level.hasChunkAt(new BlockPos(px, clicked.getY(), pz))) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz) - 1;
                BlockPos ground = new BlockPos(px, y, pz);
                BlockPos target = ground.above();
                if (ground.getY() < level.getMinY() || ground.getY() >= level.getMaxY()
                        || target.getY() < level.getMinY() || target.getY() >= level.getMaxY()
                        || !level.hasChunkAt(ground) || !level.hasChunkAt(target)
                        || !level.getWorldBorder().isWithinBounds(target)
                        || !level.mayInteract(player, target) || level.getBlockEntity(target) != null
                        || !level.getBlockState(target).isAir()
                        || !isPlantableGround(level.getBlockState(ground))) continue;
                BlockState state = sapling.defaultBlockState();
                if (state.canSurvive(level, target)) plan.put(target, state);
            }
        }
        return applySafePlan(level, player, plan, MAX_GROVE_PLACEMENTS);
    }

    public static int placeLighting(ServerLevel level, ServerPlayer player, BlockPos clicked) {
        BlockState lamp = switch (lightModes.getOrDefault(player.getUUID(), 0)) {
            case 1 -> Blocks.SEA_LANTERN.defaultBlockState();
            case 2 -> Blocks.SHROOMLIGHT.defaultBlockState();
            case 3 -> Blocks.GLOWSTONE.defaultBlockState();
            default -> Blocks.LANTERN.defaultBlockState();
        };
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        // Nine fixtures with generous spacing: a useful area-lighting pattern without a dense grid.
        for (int x = -4; x <= 4; x += 4) {
            for (int z = -4; z <= 4; z += 4) {
                int px = clicked.getX() + x;
                int pz = clicked.getZ() + z;
                if (!level.hasChunkAt(new BlockPos(px, clicked.getY(), pz))) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz);
                if (y < level.getMinY() || y >= level.getMaxY()) continue;
                BlockPos target = new BlockPos(px, y, pz);
                BlockPos supportPos = target.below();
                if (!level.hasChunkAt(target) || !level.hasChunkAt(supportPos)
                        || supportPos.getY() < level.getMinY()
                        || !level.getWorldBorder().isWithinBounds(target)
                        || !level.mayInteract(player, target) || level.getBlockEntity(target) != null
                        || !level.getBlockState(target).isAir()) continue;

                // Even glowstone can float; require a real, dry, sturdy support surface.
                BlockState support = level.getBlockState(supportPos);
                if (!support.getFluidState().isEmpty() || level.getBlockEntity(supportPos) != null
                        || !support.isFaceSturdy(level, supportPos, Direction.UP)) continue;
                if (lamp.canSurvive(level, target)) plan.put(target, lamp);
            }
        }
        return applySafePlan(level, player, plan, MAX_LIGHT_PLACEMENTS);
    }

    private static int applySafePlan(ServerLevel level, ServerPlayer player,
                                     Map<BlockPos, BlockState> plan, int maxPlacements) {
        if (plan.isEmpty()) return 0;
        if (plan.size() > maxPlacements) return -1;
        return GodcraftEditEngine.applyNaturePlan(level, player, plan);
    }

    private static void remember(Map<UUID, Integer> modes, UUID player, int mode) {
        modes.remove(player);
        modes.put(player, mode);
        while (modes.size() > MAX_TRACKED_PLAYERS) {
            UUID oldest = modes.keySet().iterator().next();
            modes.remove(oldest);
        }
    }

    private static boolean isPlantableGround(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.ROOTED_DIRT);
    }
}
