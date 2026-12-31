package dev.godcraftisles.items;

import dev.godcraftisles.tools.GodcraftNatureTools;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Dedicated server-authoritative preset wand for grove planting and area lighting. */
public final class GodcraftNatureWandItem extends Item {
    private final boolean grove;

    public GodcraftNatureWandItem(Properties properties, boolean grove) {
        super(properties);
        this.grove = grove;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() == null) return InteractionResult.PASS;
        if (context.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (!(context.getLevel() instanceof ServerLevel level)
                || !(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.PASS;
        if (!player.getAbilities().instabuild) {
            player.sendSystemMessage(Component.translatable("message.godcraftisles.creative_only"), true);
            return InteractionResult.FAIL;
        }
        if (player.isShiftKeyDown()) {
            String mode = grove ? GodcraftNatureTools.cycleGroveMode(player)
                    : GodcraftNatureTools.cycleLightMode(player);
            player.sendSystemMessage(Component.translatable(
                    grove ? "message.godcraftisles.grove.mode" : "message.godcraftisles.light.mode", mode), true);
            return InteractionResult.SUCCESS;
        }
        BlockPos clicked = context.getClickedPos();
        int count = grove ? GodcraftNatureTools.plantGrove(level, player, clicked)
                : GodcraftNatureTools.placeLighting(level, player, clicked);
        if (count < 0) {
            player.sendSystemMessage(Component.translatable("message.godcraftisles.operation.cancelled"), true);
            return InteractionResult.FAIL;
        }
        if (count == 0) {
            player.sendSystemMessage(Component.translatable(
                    "message.godcraftisles.operation.empty"), true);
            return InteractionResult.FAIL;
        }
        player.sendSystemMessage(Component.translatable(
                grove ? "message.godcraftisles.grove.planted" : "message.godcraftisles.light.placed", count), true);
        return InteractionResult.SUCCESS;
    }
}
