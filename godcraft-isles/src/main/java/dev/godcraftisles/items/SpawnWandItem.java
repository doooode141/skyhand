package dev.godcraftisles.items;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Spawns the mob selected by a spawn egg in the player's offhand. */
public final class SpawnWandItem extends Item {
    public SpawnWandItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        var player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        ItemStack selector = player.getOffhandItem();
        EntityType<?> selectedType = selector.getItem() instanceof SpawnEggItem
                ? SpawnEggItem.getType(selector) : null;

        if (selectedType == null) {
            serverPlayer.sendSystemMessage(
                    Component.translatable("message.godcraftisles.spawn_wand.hold_egg"), true);
            return InteractionResult.FAIL;
        }
        if (!player.getAbilities().instabuild) {
            serverPlayer.sendSystemMessage(
                    Component.translatable("message.godcraftisles.creative_only"), true);
            return InteractionResult.FAIL;
        }

        var spawned = selectedType.spawn(serverLevel, selector, player, context.getClickedPos(),
                EntitySpawnReason.SPAWN_ITEM_USE, true, true);
        if (spawned == null) {
            serverPlayer.sendSystemMessage(Component.translatable("message.godcraftisles.spawn_wand.failed"), true);
            return InteractionResult.FAIL;
        }
        serverPlayer.sendSystemMessage(Component.translatable(
                "message.godcraftisles.spawn_wand.spawned", selectedType.getDescription()), true);
        return InteractionResult.SUCCESS;
    }
}
