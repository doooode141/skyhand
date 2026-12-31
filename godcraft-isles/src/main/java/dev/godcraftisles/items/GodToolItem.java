package dev.godcraftisles.items;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import dev.godcraftisles.tools.GodcraftEditEngine;

/** A small, server-authoritative creative utility wand. */
public final class GodToolItem extends Item {
    public enum Action {
        HEAL,
        NOURISH,
        FLIGHT,
        TELEPORT,
        CLEAR_SKY,
        RAIN,
        PLATFORM,
        LIGHT,
        TREE,
        WATER,
        TERRAFORM,
        ARCHITECT,
        SHAPER,
        UNDO,
        SETTLEMENT,
        TERRITORY,
        DIPLOMACY
    }

    private final Action action;

    public GodToolItem(Properties properties, Action action) {
        super(properties);
        this.action = action;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        var level = context.getLevel();
        if (player == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        if (!player.getAbilities().instabuild) {
            return message(serverPlayer, "message.godcraftisles.creative_only", InteractionResult.FAIL);
        }

        BlockPos clicked = context.getClickedPos();
        return switch (action) {
            case HEAL -> {
                player.setHealth(player.getMaxHealth());
                player.setRemainingFireTicks(0);
                yield message(serverPlayer, "message.godcraftisles.heal", InteractionResult.SUCCESS);
            }
            case NOURISH -> {
                serverPlayer.getFoodData().setFoodLevel(20);
                serverPlayer.getFoodData().setSaturation(20.0F);
                yield message(serverPlayer, "message.godcraftisles.nourish", InteractionResult.SUCCESS);
            }
            case FLIGHT -> {
                var abilities = serverPlayer.getAbilities();
                abilities.mayfly = !abilities.mayfly;
                if (!abilities.mayfly) abilities.flying = false;
                serverPlayer.onUpdateAbilities();
                yield message(serverPlayer, abilities.mayfly
                        ? "message.godcraftisles.flight.enabled"
                        : "message.godcraftisles.flight.disabled", InteractionResult.SUCCESS);
            }
            case TELEPORT -> {
                BlockPos destination = clicked.above();
                serverPlayer.teleportTo(destination.getX() + 0.5,
                        destination.getY(), destination.getZ() + 0.5);
                yield message(serverPlayer, "message.godcraftisles.teleport", InteractionResult.SUCCESS);
            }
            case CLEAR_SKY -> {
                serverLevel.getServer().setWeatherParameters(6000, 0, false, false);
                yield message(serverPlayer, "message.godcraftisles.clear_sky", InteractionResult.SUCCESS);
            }
            case RAIN -> {
                serverLevel.getServer().setWeatherParameters(0, 6000, true, false);
                yield message(serverPlayer, "message.godcraftisles.rain", InteractionResult.SUCCESS);
            }
            case PLATFORM -> {
                int placed = 0;
                for (int x = -4; x <= 4; x++) {
                    for (int z = -4; z <= 4; z++) {
                        BlockPos placePos = clicked.offset(x, 1, z);
                        boolean edge = Math.abs(x) == 4 || Math.abs(z) == 4;
                        BlockState platformBlock = edge
                                ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                                : Blocks.STONE_BRICKS.defaultBlockState();
                        if (serverLevel.getBlockState(placePos).isAir()
                                && serverLevel.mayInteract(player, placePos)
                                && serverLevel.setBlockAndUpdate(placePos, platformBlock)) {
                            placed++;
                        }
                    }
                }
                yield message(serverPlayer, "message.godcraftisles.platform", InteractionResult.SUCCESS,
                        Integer.toString(placed));
            }
            case LIGHT -> {
                int placed = 0;
                for (int x = -2; x <= 2; x += 2) {
                    for (int z = -2; z <= 2; z += 2) {
                        BlockPos placePos = clicked.offset(x, 1, z);
                        if (serverLevel.getBlockState(placePos).isAir()
                                && serverLevel.mayInteract(player, placePos)
                                && serverLevel.setBlockAndUpdate(placePos, Blocks.GLOWSTONE.defaultBlockState())) {
                            placed++;
                        }
                    }
                }
                yield message(serverPlayer, "message.godcraftisles.light", InteractionResult.SUCCESS,
                        Integer.toString(placed));
            }
            case TREE -> {
                int planted = 0;
                BlockState sapling = Blocks.OAK_SAPLING.defaultBlockState();
                for (int x = -3; x <= 3; x += 3) {
                    for (int z = -3; z <= 3; z += 3) {
                        int surfaceY = serverLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                clicked.getX() + x, clicked.getZ() + z) - 1;
                        BlockPos ground = new BlockPos(clicked.getX() + x, surfaceY, clicked.getZ() + z);
                        BlockPos placePos = ground.above();
                        if (isNaturalTerrain(serverLevel.getBlockState(ground))
                                && serverLevel.getBlockState(placePos).isAir()
                                && sapling.canSurvive(serverLevel, placePos)
                                && serverLevel.mayInteract(player, placePos)
                                && serverLevel.setBlockAndUpdate(placePos, sapling)) {
                            planted++;
                        }
                    }
                }
                yield message(serverPlayer, "message.godcraftisles.tree", InteractionResult.SUCCESS,
                        Integer.toString(planted));
            }
            case WATER -> {
                BlockPos placePos = clicked.relative(context.getClickedFace());
                if (serverLevel.getBlockState(placePos).isAir()
                        && serverLevel.mayInteract(player, placePos)
                        && serverLevel.setBlockAndUpdate(placePos, Blocks.WATER.defaultBlockState())) {
                    yield message(serverPlayer, "message.godcraftisles.water", InteractionResult.SUCCESS);
                }
                yield message(serverPlayer, "message.godcraftisles.no_space", InteractionResult.FAIL);
            }
            case TERRAFORM -> {
                int columns = terraformArea(serverLevel, serverPlayer, clicked);
                yield message(serverPlayer, "message.godcraftisles.terraform", InteractionResult.SUCCESS,
                        Integer.toString(columns));
            }
            case ARCHITECT -> {
                if (serverPlayer.isShiftKeyDown()) {
                    String mode = GodcraftEditEngine.cycleArchitectMode(serverPlayer);
                    yield message(serverPlayer, "message.godcraftisles.architect.mode",
                            InteractionResult.SUCCESS, mode);
                }
                int placed = GodcraftEditEngine.buildArchitect(serverLevel, serverPlayer, clicked);
                if (placed < 0) {
                    yield message(serverPlayer, "message.godcraftisles.operation.cancelled", InteractionResult.FAIL);
                }
                yield message(serverPlayer, "message.godcraftisles.architect.built",
                        InteractionResult.SUCCESS, Integer.toString(placed));
            }
            case SHAPER -> {
                if (serverPlayer.isShiftKeyDown()) {
                    String mode = GodcraftEditEngine.cycleShaperMode(serverPlayer);
                    yield message(serverPlayer, "message.godcraftisles.shaper.mode",
                            InteractionResult.SUCCESS, mode);
                }
                int changed = GodcraftEditEngine.shapeTerrain(serverLevel, serverPlayer, clicked);
                if (changed < 0) {
                    yield message(serverPlayer, "message.godcraftisles.operation.cancelled", InteractionResult.FAIL);
                }
                yield message(serverPlayer, "message.godcraftisles.shaper.changed",
                        InteractionResult.SUCCESS, Integer.toString(changed));
            }
            case UNDO -> {
                int restored = GodcraftEditEngine.undoLast(serverLevel, serverPlayer);
                if (restored == -1) {
                    yield message(serverPlayer, "message.godcraftisles.undo.wrong_world", InteractionResult.FAIL);
                }
                if (restored == -2) {
                    yield message(serverPlayer, "message.godcraftisles.undo.pending", InteractionResult.FAIL);
                }
                if (restored == -3) {
                    yield message(serverPlayer, "message.godcraftisles.undo.stale", InteractionResult.FAIL);
                }
                if (restored == 0) {
                    yield message(serverPlayer, "message.godcraftisles.undo.none", InteractionResult.FAIL);
                }
                yield message(serverPlayer, "message.godcraftisles.undo.done",
                        InteractionResult.SUCCESS, Integer.toString(restored));
            }
            case SETTLEMENT -> {
                int villagers = buildSettlement(serverLevel, serverPlayer, clicked);
                yield message(serverPlayer, "message.godcraftisles.settlement", InteractionResult.SUCCESS,
                        Integer.toString(villagers));
            }
            case TERRITORY -> {
                if (serverLevel.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
                    yield message(serverPlayer, "message.godcraftisles.territory.overworld", InteractionResult.FAIL);
                }
                int chunkX = clicked.getX() >> 4;
                int chunkZ = clicked.getZ() >> 4;
                GodcraftTerritories territories = GodcraftTerritories.get(serverLevel);
                var playerTeam = serverPlayer.getTeam();
                String ownerKey = playerTeam == null
                        ? serverPlayer.getUUID().toString()
                        : "team:" + playerTeam.getName();
                GodcraftTerritories.ClaimResult result = territories.toggleClaim(chunkX, chunkZ, ownerKey);
                yield switch (result) {
                    case CLAIMED -> message(serverPlayer, "message.godcraftisles.territory.claimed", InteractionResult.SUCCESS,
                            chunkX + ", " + chunkZ);
                    case RELEASED -> message(serverPlayer, "message.godcraftisles.territory.released", InteractionResult.SUCCESS,
                            chunkX + ", " + chunkZ);
                    case OWNED_BY_OTHER -> {
                        String currentOwner = territories.getOwner(chunkX, chunkZ);
                        if (currentOwner != null && currentOwner.startsWith("team:")) {
                            yield message(serverPlayer, "message.godcraftisles.territory.other_team", InteractionResult.FAIL,
                                    currentOwner.substring("team:".length()));
                        }
                        yield message(serverPlayer, "message.godcraftisles.territory.other_player", InteractionResult.FAIL);
                    }
                };
            }
            case DIPLOMACY -> {
                if (serverLevel.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
                    yield message(serverPlayer, "message.godcraftisles.territory.overworld", InteractionResult.FAIL);
                }
                var playerTeam = serverPlayer.getTeam();
                if (playerTeam == null) {
                    yield message(serverPlayer, "message.godcraftisles.diplomacy.need_team", InteractionResult.FAIL);
                }
                int chunkX = clicked.getX() >> 4;
                int chunkZ = clicked.getZ() >> 4;
                GodcraftTerritories territories = GodcraftTerritories.get(serverLevel);
                String targetOwner = territories.getOwner(chunkX, chunkZ);
                String targetFaction = targetOwner != null && targetOwner.startsWith("team:")
                        ? targetOwner.substring("team:".length())
                        : "";
                GodcraftTerritories.DiplomacyResult result =
                        territories.cycleDiplomacy(chunkX, chunkZ, playerTeam.getName());
                yield switch (result) {
                    case ALLY -> message(serverPlayer, "message.godcraftisles.diplomacy.ally",
                            InteractionResult.SUCCESS, targetFaction);
                    case RIVAL -> message(serverPlayer, "message.godcraftisles.diplomacy.rival",
                            InteractionResult.SUCCESS, targetFaction);
                    case NEUTRAL -> message(serverPlayer, "message.godcraftisles.diplomacy.neutral",
                            InteractionResult.SUCCESS, targetFaction);
                    case SAME_FACTION -> message(serverPlayer, "message.godcraftisles.diplomacy.same",
                            InteractionResult.FAIL);
                    case NOT_FACTION_TERRITORY -> message(serverPlayer, "message.godcraftisles.diplomacy.not_claimed",
                            InteractionResult.FAIL);
                };
            }
        };
    }


    /** Creates a small village that follows the actual terrain surface. */
    private static int buildSettlement(ServerLevel level, ServerPlayer player, BlockPos clicked) {
        int centerX = clicked.getX();
        int centerZ = clicked.getZ();
        int centerFloor = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centerX, centerZ) - 1;
        BlockPos center = new BlockPos(centerX, centerFloor, centerZ);
        if (!isNaturalTerrain(level.getBlockState(center)) || !level.mayInteract(player, center)) {
            return 0;
        }

        // Homes are arranged around a central square. Each has its own job site and roof detail.
        int[][] homes = {{-10, -10}, {10, -10}, {-10, 10}, {10, 10}};
        BlockState[] workstations = {
                Blocks.COMPOSTER.defaultBlockState(),
                Blocks.BARREL.defaultBlockState(),
                Blocks.LECTERN.defaultBlockState(),
                Blocks.SMITHING_TABLE.defaultBlockState()
        };
        int villagers = 0;
        boolean[] built = new boolean[homes.length];

        for (int i = 0; i < homes.length; i++) {
            int homeX = centerX + homes[i][0];
            int homeZ = centerZ + homes[i][1];
            int houseFloorY = buildHouse(level, player, homeX, homeZ,
                    homes[i][0] < 0 ? Direction.EAST : Direction.WEST, workstations[i]);
            built[i] = houseFloorY >= 0;
            if (built[i]) {
                BlockPos villagerPos = findHouseInterior(level, homeX, homeZ, houseFloorY);
                if (villagerPos != null) {
                    var villager = EntityTypes.VILLAGER.spawn(level, ItemStack.EMPTY, player, villagerPos,
                            EntitySpawnReason.SPAWN_ITEM_USE, true, true);
                    if (villager != null) villagers++;
                }
            }
        }

        // A paved central square and a bell make a real village centre.
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                placePathOrPaving(level, player, centerX + x, centerZ + z, Blocks.COBBLESTONE.defaultBlockState());
            }
        }
        placeNaturalOrAir(level, player, center.above(), Blocks.BELL.defaultBlockState());

        // Three-block-wide paths follow the local ground height, instead of floating at clicked Y.
        for (int i = 0; i < homes.length; i++) {
            if (!built[i]) continue;
            int homeX = centerX + homes[i][0] - Integer.signum(homes[i][0]) * 4;
            int homeZ = centerZ + homes[i][1];
            buildPath(level, player, centerX, centerZ, homeX, homeZ);
        }

        // A small farm beside the square gives the settlement a useful landmark and food source.
        buildFarm(level, player, centerX + 1, centerZ + 13);

        return villagers;
    }

    private static int buildHouse(ServerLevel level, ServerPlayer player, int centerX, int centerZ,
                                      Direction front, BlockState workstation) {
        int minSurface = Integer.MAX_VALUE;
        int maxSurface = Integer.MIN_VALUE;
        int[][] heights = new int[7][7];

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        centerX + dx, centerZ + dz) - 1;
                BlockPos surfacePos = new BlockPos(centerX + dx, surfaceY, centerZ + dz);
                if (!isNaturalTerrain(level.getBlockState(surfacePos))
                        || !level.mayInteract(player, surfacePos)) {
                    return -1;
                }
                heights[dx + 3][dz + 3] = surfaceY;
                minSurface = Math.min(minSurface, surfaceY);
                maxSurface = Math.max(maxSurface, surfaceY);
            }
        }

        // Do not build on steep slopes: a flat floor plus shallow foundations prevents floating huts.
        if (maxSurface - minSurface > 3) return -1;
        int floorY = maxSurface;
        int frontX = front == Direction.EAST ? 3 : -3;
        int frontZ = 0;

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int groundY = heights[dx + 3][dz + 3];
                for (int y = floorY - 1; y > groundY; y--) {
                    BlockPos support = new BlockPos(centerX + dx, y, centerZ + dz);
                    if (level.getBlockState(support).isAir()
                            && level.mayInteract(player, support)) {
                        level.setBlockAndUpdate(support, Blocks.COBBLESTONE.defaultBlockState());
                    }
                }

                BlockPos floor = new BlockPos(centerX + dx, floorY, centerZ + dz);
                BlockState floorState = (Math.abs(dx) == 3 || Math.abs(dz) == 3)
                        ? Blocks.COBBLESTONE.defaultBlockState()
                        : Blocks.OAK_PLANKS.defaultBlockState();
                placeNaturalOrAir(level, player, floor, floorState);
            }
        }

        // Oak-log corners and plank walls, with a front doorway and glass windows.
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                if (!edge) continue;

                for (int dy = 1; dy <= 3; dy++) {
                    boolean corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
                    boolean doorway = dx == frontX && dz == frontZ && dy <= 2;
                    boolean window = dy == 2 && ((Math.abs(dx) == 3 && dz == 1)
                            || (Math.abs(dz) == 3 && dx == 1));
                    if (doorway) continue;

                    BlockState wallState = corner
                            ? Blocks.STRIPPED_OAK_LOG.defaultBlockState()
                            : window ? Blocks.GLASS_PANE.defaultBlockState()
                            : Blocks.OAK_PLANKS.defaultBlockState();
                    placeNaturalOrAir(level, player,
                            new BlockPos(centerX + dx, floorY + dy, centerZ + dz), wallState);
                }
            }
        }

        // A stepped roof and a little porch break up the plain-box look.
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.abs(dx) == 3 || Math.abs(dz) == 3) {
                    Direction facing = Math.abs(dx) >= Math.abs(dz)
                            ? (dx < 0 ? Direction.EAST : Direction.WEST)
                            : (dz < 0 ? Direction.SOUTH : Direction.NORTH);
                    BlockState stair = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing);
                    placeNaturalOrAir(level, player,
                            new BlockPos(centerX + dx, floorY + 4, centerZ + dz), stair);
                } else if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    placeNaturalOrAir(level, player,
                            new BlockPos(centerX + dx, floorY + 5, centerZ + dz),
                            Blocks.OAK_PLANKS.defaultBlockState());
                }
            }
        }

        BlockPos gatePos = new BlockPos(centerX + frontX, floorY + 1, centerZ + frontZ);
        placeNaturalOrAir(level, player, gatePos, Blocks.OAK_FENCE_GATE.defaultBlockState());

        // The workstation is inside the house, not on the path.
        placeNaturalOrAir(level, player, new BlockPos(centerX + 1, floorY + 1, centerZ + 1), workstation);
        placeNaturalOrAir(level, player, new BlockPos(centerX + frontX, floorY + 4, centerZ),
                Blocks.LANTERN.defaultBlockState());
        return floorY;
    }

    private static BlockPos findHouseInterior(ServerLevel level, int centerX, int centerZ, int floorY) {
        // The house is levelled to its highest ground column; try two interior positions.
        for (int[] offset : new int[][]{{-1, 0}, {0, -1}, {0, 1}, {-1, -1}}) {
            BlockPos feet = new BlockPos(centerX + offset[0], floorY + 1, centerZ + offset[1]);
            if (level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir()) {
                return feet;
            }
        }
        return null;
    }

    private static void buildPath(ServerLevel level, ServerPlayer player,
                                  int startX, int startZ, int endX, int endZ) {
        int dx = endX - startX;
        int dz = endZ - startZ;
        int steps = Math.max(Math.abs(dx), Math.abs(dz));
        if (steps == 0) return;

        for (int step = 0; step <= steps; step++) {
            double t = (double) step / steps;
            int x = startX + (int) Math.round(dx * t);
            int z = startZ + (int) Math.round(dz * t);
            for (int width = -1; width <= 1; width++) {
                int pathX = x + (Math.abs(dx) >= Math.abs(dz) ? 0 : width);
                int pathZ = z + (Math.abs(dx) >= Math.abs(dz) ? width : 0);
                placePathOrPaving(level, player, pathX, pathZ, Blocks.DIRT_PATH.defaultBlockState());
            }
        }
    }

    private static void buildFarm(ServerLevel level, ServerPlayer player, int centerX, int centerZ) {
        int waterX = centerX;
        int waterZ = centerZ;
        int waterY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, waterX, waterZ) - 1;
        BlockPos waterPos = new BlockPos(waterX, waterY, waterZ);
        if (!isNaturalTerrain(level.getBlockState(waterPos))) return;

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int x = centerX + dx;
                int z = centerZ + dz;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                BlockPos ground = new BlockPos(x, y, z);
                if (!isNaturalTerrain(level.getBlockState(ground)) || !level.mayInteract(player, ground)) continue;

                if (dx == 0 && dz == 0) {
                    level.setBlockAndUpdate(ground, Blocks.WATER.defaultBlockState());
                } else {
                    level.setBlockAndUpdate(ground, Blocks.FARMLAND.defaultBlockState());
                    placeNaturalOrAir(level, player, ground.above(), Blocks.WHEAT.defaultBlockState());
                }
            }
        }
        for (int i = -4; i <= 4; i++) {
            placeNaturalOrAir(level, player,
                    new BlockPos(centerX + i, waterY, centerZ - 4), Blocks.OAK_FENCE.defaultBlockState());
            placeNaturalOrAir(level, player,
                    new BlockPos(centerX + i, waterY, centerZ + 4), Blocks.OAK_FENCE.defaultBlockState());
        }
    }

    private static void placePathOrPaving(ServerLevel level, ServerPlayer player, int x, int z, BlockState state) {
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        BlockPos pos = new BlockPos(x, surfaceY, z);
        if (isNaturalTerrain(level.getBlockState(pos)) && level.mayInteract(player, pos)) {
            level.setBlockAndUpdate(pos, state);
        }
    }

    private static int terraformArea(ServerLevel level, ServerPlayer player, BlockPos clicked) {
        int centerX = clicked.getX();
        int centerZ = clicked.getZ();
        int centerY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centerX, centerZ) - 1;
        if (!isNaturalTerrain(level.getBlockState(new BlockPos(centerX, centerY, centerZ)))) return 0;

        int changedColumns = 0;
        int radius = 8;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double distance = Math.max(Math.abs(dx), Math.abs(dz));
                if (distance > radius) continue;

                int x = centerX + dx;
                int z = centerZ + dz;
                int currentY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                BlockPos currentTop = new BlockPos(x, currentY, z);
                if (!isNaturalTerrain(level.getBlockState(currentTop))) continue;

                double t = distance / radius;
                double blend = t * t * (3.0 - 2.0 * t);
                int targetY = (int) Math.round(centerY * (1.0 - blend) + currentY * blend);
                if (Math.abs(targetY - currentY) > 3) continue;

                boolean safe = true;
                int low = Math.min(currentY, targetY);
                int high = Math.max(currentY, targetY);
                for (int y = low; y <= high; y++) {
                    BlockState existing = level.getBlockState(new BlockPos(x, y, z));
                    if (!existing.isAir() && !isNaturalTerrain(existing)) {
                        safe = false;
                        break;
                    }
                }
                if (!safe || !level.mayInteract(player, currentTop)) continue;

                if (targetY < currentY) {
                    for (int y = currentY; y > targetY; y--) {
                        level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                } else if (targetY > currentY) {
                    for (int y = currentY + 1; y <= targetY; y++) {
                        BlockState fill = y >= targetY - 1
                                ? Blocks.DIRT.defaultBlockState()
                                : Blocks.STONE.defaultBlockState();
                        level.setBlockAndUpdate(new BlockPos(x, y, z), fill);
                    }
                }

                BlockPos top = new BlockPos(x, targetY, z);
                if (level.getBlockState(top).isAir() || isNaturalTerrain(level.getBlockState(top))) {
                    level.setBlockAndUpdate(top, Blocks.GRASS_BLOCK.defaultBlockState());
                    changedColumns++;
                }
            }
        }
        return changedColumns;
    }

    private static boolean isNaturalTerrain(BlockState state) {
        return state.isAir()
                || state.is(Blocks.GRASS_BLOCK)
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
                || state.is(Blocks.MOSS_BLOCK);
    }

    private static boolean placeNaturalOrAir(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        BlockState current = level.getBlockState(pos);
        return (current.isAir() || isNaturalTerrain(current))
                && level.mayInteract(player, pos)
                && level.setBlockAndUpdate(pos, state);
    }

    private static InteractionResult message(ServerPlayer player, String key, InteractionResult result) {
        player.sendSystemMessage(Component.translatable(key), true);
        return result;
    }

    private static InteractionResult message(ServerPlayer player, String key, InteractionResult result, Object argument) {
        player.sendSystemMessage(Component.translatable(key, argument), true);
        return result;
    }
}
