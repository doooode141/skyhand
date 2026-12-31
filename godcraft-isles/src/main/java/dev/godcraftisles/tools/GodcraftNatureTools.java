package dev.godcraftisles.tools;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Safe, bounded nature and lighting presets for the Godcraft Isles utility wands. */
public final class GodcraftNatureTools {
    private static final int MAX_PLACEMENTS = 25;
    private static final Map<UUID, Integer> groveModes = new HashMap<>();
    private static final Map<UUID, Integer> lightModes = new HashMap<>();

    private GodcraftNatureTools() { }

    public static String cycleGroveMode(ServerPlayer player) {
        int next = (groveModes.getOrDefault(player.getUUID(), 0) + 1) % 5;
        groveModes.put(player.getUUID(), next);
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
        lightModes.put(player.getUUID(), next);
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
        for (int x = -4; x <= 4; x += 2) {
            for (int z = -4; z <= 4; z += 2) {
                int px = clicked.getX() + x;
                int pz = clicked.getZ() + z;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz) - 1;
                BlockPos ground = new BlockPos(px, y, pz);
                BlockPos target = ground.above();
                if (!level.hasChunkAt(target) || !level.getWorldBorder().isWithinBounds(target)
                        || !level.mayInteract(player, target) || level.getBlockEntity(target) != null
                        || !level.getBlockState(target).isAir()
                        || !isPlantableGround(level.getBlockState(ground))) continue;
                BlockState state = sapling.defaultBlockState();
                if (state.canSurvive(level, target)) plan.put(target, state);
            }
        }
        return applySafePlan(level, player, plan);
    }

    public static int placeLighting(ServerLevel level, ServerPlayer player, BlockPos clicked) {
        BlockState lamp = switch (lightModes.getOrDefault(player.getUUID(), 0)) {
            case 1 -> Blocks.SEA_LANTERN.defaultBlockState();
            case 2 -> Blocks.SHROOMLIGHT.defaultBlockState();
            case 3 -> Blocks.GLOWSTONE.defaultBlockState();
            default -> Blocks.LANTERN.defaultBlockState();
        };
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        for (int x = -4; x <= 4; x += 2) {
            for (int z = -4; z <= 4; z += 2) {
                int px = clicked.getX() + x;
                int pz = clicked.getZ() + z;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz);
                BlockPos target = new BlockPos(px, y, pz);
                if (!level.hasChunkAt(target) || !level.getWorldBorder().isWithinBounds(target)
                        || !level.mayInteract(player, target) || level.getBlockEntity(target) != null
                        || !level.getBlockState(target).isAir()) continue;
                if (lamp.canSurvive(level, target)) plan.put(target, lamp);
            }
        }
        return applySafePlan(level, player, plan);
    }

    private static int applySafePlan(ServerLevel level, ServerPlayer player,
                                     Map<BlockPos, BlockState> plan) {
        if (plan.isEmpty() || plan.size() > MAX_PLACEMENTS) return 0;
        for (Map.Entry<BlockPos, BlockState> edit : plan.entrySet()) {
            BlockPos pos = edit.getKey();
            if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || pos.getY() < level.getMinY() || pos.getY() >= level.getMaxY()
                    || !level.mayInteract(player, pos) || level.getBlockEntity(pos) != null
                    || !level.getBlockState(pos).isAir() || !edit.getValue().canSurvive(level, pos)) {
                return 0;
            }
        }
        int placed = 0;
        for (Map.Entry<BlockPos, BlockState> edit : plan.entrySet()) {
            if (level.setBlockAndUpdate(edit.getKey(), edit.getValue())) placed++;
        }
        return placed;
    }

    private static boolean isPlantableGround(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.ROOTED_DIRT);
    }
}
