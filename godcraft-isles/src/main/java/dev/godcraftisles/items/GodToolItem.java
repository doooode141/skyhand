package dev.godcraftisles.items;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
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
        WATER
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
            return message(player, "message.godcraftisles.creative_only", InteractionResult.FAIL);
        }

        BlockPos clicked = context.getClickedPos();
        return switch (action) {
            case HEAL -> {
                player.setHealth(player.getMaxHealth());
                player.setRemainingFireTicks(0);
                yield message(player, "message.godcraftisles.heal", InteractionResult.SUCCESS);
            }
            case NOURISH -> {
                serverPlayer.getFoodData().setFoodLevel(20);
                serverPlayer.getFoodData().setSaturation(20.0F);
                yield message(player, "message.godcraftisles.nourish", InteractionResult.SUCCESS);
            }
            case FLIGHT -> {
                var abilities = serverPlayer.getAbilities();
                abilities.mayfly = !abilities.mayfly;
                if (!abilities.mayfly) abilities.flying = false;
                serverPlayer.onUpdateAbilities();
                yield message(player, abilities.mayfly
                        ? "message.godcraftisles.flight.enabled"
                        : "message.godcraftisles.flight.disabled", InteractionResult.SUCCESS);
            }
            case TELEPORT -> {
                BlockPos destination = clicked.above();
                serverPlayer.teleportTo(destination.getX() + 0.5,
                        destination.getY(), destination.getZ() + 0.5);
                yield message(player, "message.godcraftisles.teleport", InteractionResult.SUCCESS);
            }
            case CLEAR_SKY -> {
                serverLevel.getServer().setWeatherParameters(6000, 0, false, false);
                yield message(player, "message.godcraftisles.clear_sky", InteractionResult.SUCCESS);
            }
            case RAIN -> {
                serverLevel.getServer().setWeatherParameters(0, 6000, true, false);
                yield message(player, "message.godcraftisles.rain", InteractionResult.SUCCESS);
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
                yield message(player, "message.godcraftisles.platform", InteractionResult.SUCCESS,
                        Integer.toString(placed));
            }
            case LIGHT -> {
                BlockPos placePos = clicked.relative(context.getClickedFace());
                if (!serverLevel.getBlockState(placePos).isAir()) placePos = clicked.above();
                if (serverLevel.getBlockState(placePos).isAir()
                        && serverLevel.mayInteract(player, placePos)
                        && serverLevel.setBlockAndUpdate(placePos, Blocks.GLOWSTONE.defaultBlockState())) {
                    yield message(player, "message.godcraftisles.light", InteractionResult.SUCCESS);
                }
                yield message(player, "message.godcraftisles.no_space", InteractionResult.FAIL);
            }
            case TREE -> {
                BlockPos placePos = clicked.above();
                BlockState sapling = Blocks.OAK_SAPLING.defaultBlockState();
                if (serverLevel.getBlockState(placePos).isAir()
                        && sapling.canSurvive(serverLevel, placePos)
                        && serverLevel.mayInteract(player, placePos)
                        && serverLevel.setBlockAndUpdate(placePos, sapling)) {
                    yield message(player, "message.godcraftisles.tree", InteractionResult.SUCCESS);
                }
                yield message(player, "message.godcraftisles.no_space", InteractionResult.FAIL);
            }
            case WATER -> {
                BlockPos placePos = clicked.relative(context.getClickedFace());
                if (serverLevel.getBlockState(placePos).isAir()
                        && serverLevel.mayInteract(player, placePos)
                        && serverLevel.setBlockAndUpdate(placePos, Blocks.WATER.defaultBlockState())) {
                    yield message(player, "message.godcraftisles.water", InteractionResult.SUCCESS);
                }
                yield message(player, "message.godcraftisles.no_space", InteractionResult.FAIL);
            }
        };
    }

    private static InteractionResult message(Player player, String key, InteractionResult result) {
        player.displayClientMessage(Component.translatable(key), true);
        return result;
    }

    private static InteractionResult message(Player player, String key, InteractionResult result, Object argument) {
        player.displayClientMessage(Component.translatable(key, argument), true);
        return result;
    }
}
