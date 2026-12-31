package dev.godcraftisles.items;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.state.BlockState;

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
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        BlockPos placePos = clicked.offset(x, 1, z);
                        if (serverLevel.getBlockState(placePos).isAir()
                                && serverLevel.mayInteract(player, placePos)
                                && serverLevel.setBlockAndUpdate(placePos, Blocks.STONE_BRICKS.defaultBlockState())) {
                            placed++;
                        }
                    }
                }
                yield message(serverPlayer, "message.godcraftisles.platform", InteractionResult.SUCCESS,
                        Integer.toString(placed));
            }
            case LIGHT -> {
                BlockPos placePos = clicked.relative(context.getClickedFace());
                if (!serverLevel.getBlockState(placePos).isAir()) placePos = clicked.above();
                if (serverLevel.getBlockState(placePos).isAir()
                        && serverLevel.mayInteract(player, placePos)
                        && serverLevel.setBlockAndUpdate(placePos, Blocks.GLOWSTONE.defaultBlockState())) {
                    yield message(serverPlayer, "message.godcraftisles.light", InteractionResult.SUCCESS);
                }
                yield message(serverPlayer, "message.godcraftisles.no_space", InteractionResult.FAIL);
            }
            case TREE -> {
                BlockPos placePos = clicked.above();
                BlockState sapling = Blocks.OAK_SAPLING.defaultBlockState();
                if (serverLevel.getBlockState(placePos).isAir()
                        && sapling.canSurvive(serverLevel, placePos)
                        && serverLevel.mayInteract(player, placePos)
                        && serverLevel.setBlockAndUpdate(placePos, sapling)) {
                    yield message(serverPlayer, "message.godcraftisles.tree", InteractionResult.SUCCESS);
                }
                yield message(serverPlayer, "message.godcraftisles.no_space", InteractionResult.FAIL);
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


    /** Builds four small, non-destructive huts and spawns one vanilla villager in each. */
    private static int buildSettlement(ServerLevel level, ServerPlayer player, BlockPos origin) {
        int villagers = 0;
        int[][] homes = {{-6, -6}, {6, -6}, {-6, 6}, {6, 6}};
        BlockState[] workstations = {
                Blocks.COMPOSTER.defaultBlockState(),
                Blocks.BARREL.defaultBlockState(),
                Blocks.LECTERN.defaultBlockState(),
                Blocks.SMITHING_TABLE.defaultBlockState()
        };

        for (int homeIndex = 0; homeIndex < homes.length; homeIndex++) {
            int[] home = homes[homeIndex];
            int centerX = home[0];
            int centerZ = home[1];
            int inwardWallX = centerX < 0 ? 2 : -2;

            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean wall = Math.abs(x) == 2 || Math.abs(z) == 2;
                    if (wall) {
                        for (int y = 1; y <= 3; y++) {
                            boolean doorway = x == inwardWallX && z == 0 && y <= 2;
                            if (!doorway) {
                                placeIfAir(level, player, origin.offset(centerX + x, y, centerZ + z),
                                        Blocks.OAK_PLANKS.defaultBlockState());
                            }
                        }
                    }
                    placeIfAir(level, player, origin.offset(centerX + x, 4, centerZ + z),
                            Blocks.OAK_PLANKS.defaultBlockState());
                }
            }

            placeIfAir(level, player, origin.offset(centerX + 1, 1, centerZ + 1), workstations[homeIndex]);

            BlockPos villagerPos = origin.offset(centerX, 1, centerZ);
            if (level.getBlockState(villagerPos).isAir()
                    && level.getBlockState(villagerPos.above()).isAir()
                    && level.mayInteract(player, villagerPos)) {
                var villager = EntityTypes.VILLAGER.spawn(level, ItemStack.EMPTY, player, villagerPos,
                        EntitySpawnReason.SPAWN_ITEM_USE, true, true);
                if (villager != null) villagers++;
            }
        }

        placeIfAir(level, player, origin.above(), Blocks.BELL.defaultBlockState());
        return villagers;
    }

    private static boolean placeIfAir(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        return level.getBlockState(pos).isAir()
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
