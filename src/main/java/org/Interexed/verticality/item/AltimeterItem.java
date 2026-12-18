package org.Interexed.verticality.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class AltimeterItem extends Item {

    public AltimeterItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {

        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide()) {

            int elevation = player.getBlockY()
                    - level.getSeaLevel();

            String reading = elevation > 0
                    ? "+" + elevation
                    : String.valueOf(elevation);

            player.displayClientMessage(
                    Component.literal("Elevation: " + reading + " m"),
                    true
            );
        }

        return InteractionResultHolder.sidedSuccess(
                stack, level.isClientSide()
        );
    }
}