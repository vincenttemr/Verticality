package org.Interexed.verticality;

import com.mojang.logging.LogUtils;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.Interexed.verticality.item.ModItems;
import org.slf4j.Logger;
import net.neoforged.neoforge.common.NeoForge;
import org.Interexed.verticality.item.ClimbingPickItem;

@Mod(Verticality.MODID)
public class Verticality {

    public static final String MODID = "verticality";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Verticality(IEventBus modEventBus) {

        ModItems.register(modEventBus);

        NeoForge.EVENT_BUS.addListener(
                ClimbingPickItem::onClimbingKnockback
        );

        modEventBus.addListener(this::addCreative);

        LOGGER.info("Verticality is loading!");
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {

        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {

            event.accept(ModItems.STONE_CLIMBING_PICK.get());
            event.accept(ModItems.IRON_CLIMBING_PICK.get());
            event.accept(ModItems.GOLDEN_CLIMBING_PICK.get());
            event.accept(ModItems.DIAMOND_CLIMBING_PICK.get());
            event.accept(ModItems.NETHERITE_CLIMBING_PICK.get());
            event.accept(ModItems.ALTIMETER.get());
            event.accept(ModItems.DEPTH_GAUGE.get());

        }
    }
}