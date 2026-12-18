package org.Interexed.verticality.item;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.Interexed.verticality.Verticality;

public class ModItems {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(Verticality.MODID);

    // Climbing Picks

    public static final DeferredItem<ClimbingPickItem> STONE_CLIMBING_PICK =
            ITEMS.register("stone_climbing_pick",
                    () -> new ClimbingPickItem(ClimbingPickTier.STONE));

    public static final DeferredItem<ClimbingPickItem> IRON_CLIMBING_PICK =
            ITEMS.register("iron_climbing_pick",
                    () -> new ClimbingPickItem(ClimbingPickTier.IRON));

    public static final DeferredItem<ClimbingPickItem> GOLDEN_CLIMBING_PICK =
            ITEMS.register("golden_climbing_pick",
                    () -> new ClimbingPickItem(ClimbingPickTier.GOLD));

    public static final DeferredItem<ClimbingPickItem> DIAMOND_CLIMBING_PICK =
            ITEMS.register("diamond_climbing_pick",
                    () -> new ClimbingPickItem(ClimbingPickTier.DIAMOND));

    public static final DeferredItem<ClimbingPickItem> NETHERITE_CLIMBING_PICK =
            ITEMS.register("netherite_climbing_pick",
                    () -> new ClimbingPickItem(ClimbingPickTier.NETHERITE));

    //Altimeter item
    public static final DeferredItem<AltimeterItem> ALTIMETER =
            ITEMS.register("altimeter", AltimeterItem::new);
    public static final DeferredItem<DepthGaugeItem> DEPTH_GAUGE =
            ITEMS.register("depth_gauge", DepthGaugeItem::new);

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}