package dev.godcraftisles.items;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Spawns the mob selected by a spawn egg in the player's offhand.
 * All entity creation happens on the logical server.
 */
public final class SpawnWandItem extends Item {
    public SpawnWandItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        var player = context.getPlayer();

        if (player == null) {
            return InteractionResult.PASS;
        }

        ItemStack selector = player.getOffhandItem();
        EntityType<?> selectedType = selector.getItem() instanceof SpawnEggItem
                ? SpawnEggItem.getType(selector)
                : null;

        if (selectedType == null) {
            if (!level.isClientSide()) {
                player.displayClientMessage(
                        Component.translatable("message.godcraftisles.spawn_wand.hold_egg"),
                        true
                );
            }
            return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        }

        // Creative players can use the sandbox wand. The server owns the spawn,
        // which keeps the result authoritative on both integrated and dedicated servers.
        if (!player.getAbilities().instabuild) {
            if (!level.isClientSide()) {
                player.displayClientMessage(
                        Component.translatable("message.godcraftisles.spawn_wand.creative_only"),
                        true
                );
            }
            return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        }

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        BlockPos spawnPos = context.getClickedPos();
        var spawned = selectedType.spawn(
                serverLevel,
                selector,
                player,
                spawnPos,
                EntitySpawnReason.SPAWN_ITEM_USE,
                true,
                true
        );

        if (spawned == null) {
            player.displayClientMessage(
                    Component.translatable("message.godcraftisles.spawn_wand.failed"),
                    true
            );
            return InteractionResult.FAIL;
        }

        player.displayClientMessage(
                Component.translatable(
                        "message.godcraftisles.spawn_wand.spawned",
                        selectedType.getDescription()
                ),
                true
        );
        return InteractionResult.SUCCESS;
    }
}
