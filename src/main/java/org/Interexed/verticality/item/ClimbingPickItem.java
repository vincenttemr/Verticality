


package org.Interexed.verticality.item;

import java.util.Map;
import com.google.common.collect.MapMaker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import org.Interexed.verticality.Verticality;
import net.minecraft.world.item.Tiers;

public class ClimbingPickItem extends Item {
    private final ClimbingPickTier tier;
    private static final String COOLDOWN_KEY = "verticality_cooldown_end";
    private static final double REACH = 2.5;
    // Hunger and exhaustion
    private static final float ATTACH_EXHAUSTION = 0.10F;
    private static final float CLIMB_EXHAUSTION = 4.0F;
    private static final float HANG_EXHAUSTION = 0.10F;
    private static final float CEILING_EXHAUSTION = 0.20F;
    // Blocks that climbing picks cannot attach to
    private static final TagKey<Block> UNCLIMBABLE =
            TagKey.create(
                    Registries.BLOCK,
                    ResourceLocation.fromNamespaceAndPath(
                            Verticality.MODID,
                            "unclimbable"
                    )
            );
    // Allow a little movement after the initial click, including changes in eye height.
    private static final double RELEASE_DISTANCE = REACH + 0.25;

    // One active hand per player. Client and server have distinct Player instances.
    // No player or level references in the value, so old sessions can be collected.
    private record Anchor(
            ResourceKey<Level> dimension,
            BlockPos pos,
            Block block,
            Direction face,
            Vec3 hit,
            double startY,
            double slipDistance
    ) {}
    private static final Map<Player, Anchor> ANCHORS =
            new MapMaker().weakKeys().makeMap();

    // Remember which hand last successfully attached
    private static final Map<Player, InteractionHand> LAST_HAND =
            new MapMaker().weakKeys().makeMap();

    public ClimbingPickItem(ClimbingPickTier tier) {
        super(createProperties(tier));
        this.tier = tier;
    }

    private static Properties createProperties(ClimbingPickTier tier) {
        Properties properties = new Properties().durability(tier.getDurability());
        if (tier.isFireResistant()) properties.fireResistant();
        return properties;
    }

    public ClimbingPickTier getTier() {
        return tier;
    }

    // Vanilla anvil repair
    @Override
    public boolean isValidRepairItem(
            ItemStack stack, ItemStack repairCandidate) {

        Tiers material = switch (tier) {
            case STONE -> Tiers.STONE;
            case IRON -> Tiers.IRON;
            case GOLD -> Tiers.GOLD;
            case DIAMOND -> Tiers.DIAMOND;
            case NETHERITE -> Tiers.NETHERITE;
        };

        return material.getRepairIngredient()
                .test(repairCandidate);
    }

    private boolean isOnCooldown(ItemStack stack, Level level) {
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return level.getGameTime() < data.copyTag().getLong(COOLDOWN_KEY);
    }

    private void applyCooldown(ItemStack stack, Level level) {
        long end = level.getGameTime() + tier.getCooldown();

        CustomData.update(
                DataComponents.CUSTOM_DATA,
                stack,
                tag -> tag.putLong(COOLDOWN_KEY, end)
        );
    }

    // Estimate fall damage before armour and enchantments
    private int getFallArrestDamage(Player player) {

        if (player.onGround() || player.fallDistance <= 0) {
            return 0;
        }

        double safeDistance = player.getAttributeValue(
                Attributes.SAFE_FALL_DISTANCE
        );

        double multiplier = player.getAttributeValue(
                Attributes.FALL_DAMAGE_MULTIPLIER
        );

        MobEffectInstance jumpBoost =
                player.getEffect(MobEffects.JUMP);

        int bonus = jumpBoost == null
                ? 0
                : jumpBoost.getAmplifier() + 1;

        double distance = player.fallDistance
                - safeDistance - bonus;

        int fallDamage = Math.max(
                0,
                (int) Math.ceil(distance * multiplier)
        );

        return Math.round(
                (float) fallDamage / tier.getFallDamageDivisor()
        );
    }

    // Calculate sliding distance based on fall distance
    private double getSlipDistance(Player player) {

        if (player.onGround() || player.fallDistance <= 3) {
            return 0;
        }

        double fallFactor = Math.clamp(
                (player.fallDistance - 3.0) / 17.0,
                0.0,
                1.0
        );

        return tier.getMaxSlip() * fallFactor;
    }

    private InteractionHand selectHand(
            Player player, Level level, Direction face) {

        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();

        boolean mainReady =
                main.getItem() instanceof ClimbingPickItem mainPick
                        && !mainPick.isOnCooldown(main, level)
                        && (face != Direction.DOWN
                        || mainPick.getTier().canAttachToCeiling());

        boolean offReady =
                off.getItem() instanceof ClimbingPickItem offPick
                        && !offPick.isOnCooldown(off, level)
                        && (face != Direction.DOWN
                        || offPick.getTier().canAttachToCeiling());

        // Alternate when both picks are available
        if (mainReady && offReady) {

            if (LAST_HAND.get(player) == InteractionHand.MAIN_HAND) {
                return InteractionHand.OFF_HAND;
            }

            return InteractionHand.MAIN_HAND;
        }

        // Only one pick available
        if (mainReady) {
            return InteractionHand.MAIN_HAND;
        }

        if (offReady) {
            return InteractionHand.OFF_HAND;
        }

        // Neither pick available
        return null;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        Direction face = context.getClickedFace();

        if (player == null || player.isUsingItem()) {
            return InteractionResult.PASS;
        }

// Select the appropriate climbing pick
        InteractionHand hand = selectHand(player, level, face);

        if (hand == null) {
            return InteractionResult.FAIL;
        }

        ItemStack stack = player.getItemInHand(hand);

        ClimbingPickItem activePick =
                (ClimbingPickItem) stack.getItem();

        BlockPos pos = context.getClickedPos().immutable();
        BlockState state = level.getBlockState(pos);
        // Prevent attachment to restricted surfaces
        if (state.is(UNCLIMBABLE)) {
            return InteractionResult.PASS;
        }
        Vec3 hit = context.getClickLocation();
        if (face == Direction.UP
                || !state.isFaceSturdy(level, pos, face)
                || player.getEyePosition().distanceToSqr(hit) > REACH * REACH) {
            return InteractionResult.PASS;
        }

        // Attachment and fall arrest durability
        if (!level.isClientSide()) {

            int fallDamage = activePick.getFallArrestDamage(player);

            int durabilityCost = 1 + fallDamage;

            stack.hurtAndBreak(
                    durabilityCost,
                    player,
                    LivingEntity.getSlotForHand(hand)
            );

            // If the pick breaks, fail to arrest the fall
            if (stack.isEmpty()) {
                return InteractionResult.CONSUME;
            }
        }

        player.startUsingItem(hand);

        if (player.isUsingItem()) {
            double slipDistance = face == Direction.DOWN
                    ? 0.0
                    : activePick.getSlipDistance(player);

            Anchor anchor = new Anchor(
                    level.dimension(),
                    pos,
                    state.getBlock(),
                    face,
                    hit,
                    player.getY(),
                    slipDistance
            );

            player.fallDistance = 0;
            ANCHORS.put(player, anchor);

            LAST_HAND.put(player, hand);

            if (level instanceof ServerLevel server) {

                player.causeFoodExhaustion(ATTACH_EXHAUSTION);

                playImpact(server, player, state, anchor);
            }
        }
        return InteractionResult.CONSUME;
    }

    // Play impact sounds and spawn block particles
    private static void playImpact(ServerLevel server, Player player,
                                   BlockState state, Anchor anchor) {

        Vec3 hit = anchor.hit();

        // Material-dependent impact sound
        var sounds = state.getSoundType(server, anchor.pos(), player);

        float pitch = sounds.getPitch()
                * (0.95F + server.getRandom().nextFloat() * 0.1F);

        server.playSound(null, hit.x, hit.y, hit.z,
                sounds.getHitSound(),
                SoundSource.BLOCKS,
                sounds.getVolume() * 0.75F,
                pitch);

        // Block particles
        Direction face = anchor.face();

        Vec3 origin = hit.add(
                face.getStepX() * 0.08,
                face.getStepY() * 0.08,
                face.getStepZ() * 0.08
        );

        server.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, state),
                origin.x, origin.y, origin.z,
                5, 0.035, 0.05, 0.035, 0.04
        );
    }

    private static void playSlideEffects(
            ServerLevel server,
            Player player,
            Anchor anchor,
            double progress) {

        Direction face = anchor.face();

        double slid = Math.clamp(
                anchor.startY() - player.getY(),
                0.0,
                anchor.slipDistance()
        );

        Vec3 hit = anchor.hit().add(0, -slid, 0);

        BlockPos pos = BlockPos.containing(hit.add(
                -face.getStepX() * 0.01,
                0,
                -face.getStepZ() * 0.01
        ));

        BlockState state = server.getBlockState(pos);

        var sounds = state.getSoundType(server, pos, player);

        // Gradually decrease scraping volume
        float volume = (float) (0.65 * (1.0 - progress));

        server.playSound(
                null,
                hit.x, hit.y, hit.z,
                sounds.getHitSound(),
                SoundSource.BLOCKS,
                volume,
                0.75F
        );

        // More particles at higher sliding speeds
        int particles = Math.max(1, (int) (
                anchor.slipDistance() * (1.0 - progress)
        ));

        server.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, state),
                hit.x + face.getStepX() * 0.08,
                hit.y,
                hit.z + face.getStepZ() * 0.08,
                particles,
                0.04, 0.08, 0.04,
                0.025
        );
    }

    // Always check the original hit point, regardless of where the player looks now.
    private static boolean validAnchor(Player player, Level level, Anchor anchor) {
        if (anchor == null || !anchor.dimension().equals(level.dimension())) return false;
        // Account for the pick sliding down the wall
        double slid = Math.clamp(
                anchor.startY() - player.getY(),
                0.0,
                anchor.slipDistance()
        );

        Vec3 currentHit = anchor.hit().add(0, -slid, 0);

        if (player.getEyePosition().distanceToSqr(currentHit)
                > RELEASE_DISTANCE * RELEASE_DISTANCE) {
            return false;
        }

// Verify that a supporting wall still exists below
        if (slid > 0) {

            Direction face = anchor.face();

            Vec3 insideWall = currentHit.add(
                    -face.getStepX() * 0.01,
                    0,
                    -face.getStepZ() * 0.01
            );

            BlockPos slidePos = BlockPos.containing(insideWall);

            if (!level.isLoaded(slidePos)) {
                return false;
            }

            BlockState slideState = level.getBlockState(slidePos);

            if (slideState.is(UNCLIMBABLE)
                    || !slideState.isFaceSturdy(level, slidePos, face)) {
                return false;
            }
        }
        if (!level.isLoaded(anchor.pos())) return false;

        BlockState current = level.getBlockState(anchor.pos());
        return current.is(anchor.block())
                && !current.is(UNCLIMBABLE)
                && current.isFaceSturdy(
                level, anchor.pos(), anchor.face()
        );
    }

    private boolean expired(int remaining) {
        int limit = tier.getHangDuration();
        return limit >= 0 && Integer.MAX_VALUE - remaining >= limit;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return Integer.MAX_VALUE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof Player player)) return;
        if (expired(remaining) || !validAnchor(player, level, ANCHORS.get(player))) {
            ANCHORS.remove(player);

            // Stop directly. Calling releaseUsingItem here could trigger a pull-up.
            player.stopUsingItem();
            return;
        }
        Anchor anchor = ANCHORS.get(player);

        int elapsedTicks = Integer.MAX_VALUE - remaining;

        double slip = anchor.slipDistance();

        // Consume exhaustion every second
        if (!level.isClientSide()
                && elapsedTicks > 0
                && elapsedTicks % 20 == 0) {

            if (anchor.face() == Direction.DOWN) {
                player.causeFoodExhaustion(CEILING_EXHAUSTION);
            } else {
                player.causeFoodExhaustion(HANG_EXHAUSTION);
            }
        }


// Gradually arrest the player's fall
        if (slip > 0 && elapsedTicks < 20) {

            double progress = (elapsedTicks + 1) / 20.0;

            // Ease-out deceleration
            double targetDistance =
                    slip * progress * (2.0 - progress);

            double distanceFallen =
                    anchor.startY() - player.getY();

            double downwardSpeed = Math.clamp(
                    targetDistance - distanceFallen,
                    0.0,
                    0.8
            );

            player.setDeltaMovement(0, -downwardSpeed, 0);

            // Sliding sounds and particles every 3 ticks
            if (level instanceof ServerLevel server
                    && elapsedTicks % 3 == 0
                    && downwardSpeed > 0.01) {

                playSlideEffects(server, player, anchor, progress);
            }


        } else {

            // Firm grip established
            player.setDeltaMovement(0, 0, 0);

            if (elapsedTicks == 20
                    && slip > 0.1
                    && level instanceof ServerLevel server) {

                Vec3 grip = anchor.hit().add(0, -slip, 0);

                server.playSound(
                        null,
                        grip.x, grip.y, grip.z,
                        net.minecraft.sounds.SoundEvents.CHAIN_HIT,
                        SoundSource.PLAYERS,
                        0.45F,
                        1.4F
                );
            }

        }

        player.fallDistance = 0;
    }

    @Override
    public void onStopUsing(ItemStack stack,
                            LivingEntity entity,
                            int count) {

        if (!(entity instanceof Player player)) {
            return;
        }

        Level level = player.level();

        // Apply cooldown whenever usage ends
        applyCooldown(stack, level);

        // Clear any remaining anchor
        ANCHORS.remove(player);
    }



    @Override
    public void releaseUsing(ItemStack stack, Level level,
                             LivingEntity entity, int timeLeft) {

        if (!(entity instanceof Player player)) return;

        // Server controls propulsion and hunger
        if (level.isClientSide()) return;

        Anchor anchor = ANCHORS.get(player);

        if (anchor == null) {
            System.out.println("[Verticality] Missing anchor");
            return;
        }

        int elapsedTicks = Integer.MAX_VALUE - timeLeft;

        // Prevent propulsion during sliding
        if (anchor.slipDistance() > 0 && elapsedTicks < 20) {
            System.out.println("[Verticality] Still sliding");
            return;
        }

        // Safe disengagement
        if (player.isShiftKeyDown()) return;

        // Expired grip
        if (expired(timeLeft)) return;

        // Invalid attachment
        if (!validAnchor(player, level, anchor)) {
            System.out.println("[Verticality] Invalid anchor");
            return;
        }

        // Ceiling disengagement
        if (anchor.face() == Direction.DOWN) return;

        // Consume hunger
        player.causeFoodExhaustion(CLIMB_EXHAUSTION);

        // Propel upwards
        player.setDeltaMovement(0, getLaunchVelocity(), 0);
        player.hurtMarked = true;
        player.fallDistance = 0;
    }

    private double getLaunchVelocity() {
        return switch (tier) {
            case STONE -> 0.4635;
            case IRON -> 0.5449;
            case GOLD, NETHERITE -> 0.7453;
            case DIAMOND -> 0.6848;
        };
    }

    public static void onClimbingKnockback(
            LivingKnockBackEvent event) {

        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        if (!ANCHORS.containsKey(player)) {
            return;
        }

        if (!player.isUsingItem()) {
            return;
        }

        ItemStack stack = player.getUseItem();

        if (stack.getItem() instanceof ClimbingPickItem pick) {

            float resistance = pick.getTier()
                    .getGripResistance();

            if (resistance > 0) {

                event.setStrength(
                        event.getStrength() * (1.0F - resistance)
                );
            }
        }
    }

}
