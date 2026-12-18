package org.Interexed.verticality.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

public class DepthGaugeItem extends Item {

    public DepthGaugeItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {

        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide()) {

            // Prevent readings in dimensions with ceilings
            if (level.dimensionType().hasCeiling()) {

                player.displayClientMessage(
                        Component.translatable(
                                "message.verticality.depth_unavailable"
                        ),
                        true
                );

                return InteractionResultHolder.consume(stack);
            }

            // Find surface elevation
            int surfaceY = level.getHeight(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    player.getBlockX(),
                    player.getBlockZ()
            );

            // Calculate depth
            int depth = Math.max(
                    0,
                    surfaceY - player.getBlockY()
            );

            // Display measurement
            player.displayClientMessage(
                    Component.translatable(
                            "message.verticality.depth",
                            depth
                    ),
                    true
            );
        }

        return InteractionResultHolder.sidedSuccess(
                stack, level.isClientSide()
        );
    }
}