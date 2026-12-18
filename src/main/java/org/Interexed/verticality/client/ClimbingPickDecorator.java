


package org.Interexed.verticality.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import org.Interexed.verticality.Verticality;
import org.Interexed.verticality.item.ClimbingPickItem;
import org.Interexed.verticality.item.ModItems;

@EventBusSubscriber(modid = Verticality.MODID, value = Dist.CLIENT)
public final class ClimbingPickDecorator {
    // Must match the key written by ClimbingPickItem.applyCooldown.
    private static final String COOLDOWN_KEY = "verticality_cooldown_end";
    private static final boolean SHOW_GRIP_METER = true;

    // GUI pixels. Positive X moves right, positive Y moves down.
    private static final int GRIP_X_OFFSET = 0;
    private static final int GRIP_Y_OFFSET = 0;

    private ClimbingPickDecorator() {}

    @SubscribeEvent
    public static void registerDecorations(RegisterItemDecorationsEvent event) {
        IItemDecorator overlay = (graphics, font, stack, x, y) -> {
            drawCooldown(graphics, stack, x, y);
            return false; // No render state needs resetting.
        };
        event.register(ModItems.STONE_CLIMBING_PICK.get(), overlay);
        event.register(ModItems.IRON_CLIMBING_PICK.get(), overlay);
        event.register(ModItems.GOLDEN_CLIMBING_PICK.get(), overlay);
        event.register(ModItems.DIAMOND_CLIMBING_PICK.get(), overlay);
        event.register(ModItems.NETHERITE_CLIMBING_PICK.get(), overlay);
    }

    private static void drawCooldown(GuiGraphics graphics, ItemStack stack, int x, int y) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(stack.getItem() instanceof ClimbingPickItem pick)) return;

        int duration = pick.getTier().getCooldown();
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (duration <= 0 || data == null) return;

        long end = data.copyTag().getLong(COOLDOWN_KEY);
        long ticksLeft = end - mc.level.getGameTime();
        if (ticksLeft <= 0) return;

        // Subtract the partial tick to animate between game ticks.
        double remaining = ticksLeft - mc.getTimer().getGameTimeDeltaPartialTick(false);
        int height = (int) Math.ceil(16 * Math.clamp(remaining / duration, 0.0, 1.0));
        if (height > 0) {
            graphics.fill(x, y + 16 - height, x + 16, y + 16, 200, 0x7FFFFFFF);
        }
    }

    // Keep the original position as a minimum, with clearance above both HUD stacks.
    private static int gripY(int screenHeight, int leftHeight, int rightHeight) {
        int occupied = Math.max(leftHeight, rightHeight);
        int bottomInset = Math.max(53, occupied + 4);
        return Math.clamp(screenHeight - bottomInset + GRIP_Y_OFFSET, 1, screenHeight - 4);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void registerGripMeter(RegisterGuiLayersEvent event) {
        if (!SHOW_GRIP_METER) return;
        // Register late so health, armour and compatible mod bars have reported their heights.
        event.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(Verticality.MODID, "grip_meter"),
                (graphics, timer) -> {
                    Minecraft mc = Minecraft.getInstance();
                    var player = mc.player;
                    if (mc.options.hideGui || player == null || !player.isUsingItem()) return;
                    if (!(player.getUseItem().getItem() instanceof ClimbingPickItem pick)) return;

                    int duration = pick.getTier().getHangDuration();
                    if (duration <= 0) return; // Unlimited grip.
                    double elapsed = player.getTicksUsingItem()
                            + timer.getGameTimeDeltaPartialTick(false);
                    double fraction = Math.clamp(1.0 - elapsed / duration, 0.0, 1.0);

                    int width = 64;
                    int x = Math.clamp((graphics.guiWidth() - width) / 2 + GRIP_X_OFFSET,
                            1, graphics.guiWidth() - width - 1);
                    int y = gripY(graphics.guiHeight(), mc.gui.leftHeight, mc.gui.rightHeight);
                    int colour = fraction <= 0.2 ? 0xFFFF6759 : 0xFF91DCC2;
                    graphics.fill(x - 1, y - 1, x + width + 1, y + 4, 0xCC141414);
                    int filled = (int) Math.ceil(width * fraction);
                    if (filled > 0) graphics.fill(x, y, x + filled, y + 3, colour);
                });
    }
}

