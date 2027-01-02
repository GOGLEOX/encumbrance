package com.lefoxxy.encumbrance.event;

import com.lefoxxy.encumbrance.EncumbranceMod;
import com.lefoxxy.encumbrance.config.EncumbranceConfig;
import com.lefoxxy.encumbrance.network.EncumbranceNetwork;
import com.lefoxxy.encumbrance.weight.WeightManager;
import com.lefoxxy.encumbrance.weight.WeightSnapshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerMovementHandler {
    private static final UUID ENCUMBRANCE_SPEED_MODIFIER_ID = UUID.fromString("4a10fa13-559f-4aa6-a2c0-77155c522e6d");
    private static final String ENCUMBRANCE_SPEED_MODIFIER_NAME = EncumbranceMod.MOD_ID + ".movement_penalty";
    private static final Map<UUID, Float> SENT_JUMP_PENALTIES = new ConcurrentHashMap<>();

    private PlayerMovementHandler() {
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) {
            return;
        }

        AttributeInstance movementSpeed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movementSpeed == null) {
            return;
        }

        if (!WeightManager.shouldAffect(player)) {
            removeMovementPenalty(movementSpeed);
            WeightManager.clearCachedSnapshot(player);
            syncJumpPenalty(player, 0.0F);
            return;
        }

        WeightSnapshot snapshot = WeightManager.getOrUpdateSnapshot(player);
        syncJumpPenalty(player, calculateJumpPenalty(snapshot));
        if (!snapshot.isEncumbered()) {
            removeMovementPenalty(movementSpeed);
            return;
        }

        setMovementPenalty(movementSpeed, -calculateMovementPenalty(player, snapshot));
        applyRealismHungerDrain(player, snapshot);
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        cleanupPlayer(event.getEntity());
        SENT_JUMP_PENALTIES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        WeightManager.clearCachedSnapshot(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        cleanupPlayer(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        cleanupPlayer(event.getOriginal());
        WeightManager.clearCachedSnapshot(event.getEntity());
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player player) {
            cleanupPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onItemPickup(EntityItemPickupEvent event) {
        WeightManager.clearCachedSnapshot(event.getEntity());
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        WeightManager.clearCachedSnapshot(event.getPlayer());
    }

    private static void setMovementPenalty(AttributeInstance movementSpeed, double penalty) {
        // Touching the attribute sends it to every nearby player, so leave it alone while nothing changed.
        AttributeModifier current = movementSpeed.getModifier(ENCUMBRANCE_SPEED_MODIFIER_ID);
        if (current != null && current.getAmount() == penalty) {
            return;
        }

        removeMovementPenalty(movementSpeed);
        movementSpeed.addTransientModifier(new AttributeModifier(
                ENCUMBRANCE_SPEED_MODIFIER_ID,
                ENCUMBRANCE_SPEED_MODIFIER_NAME,
                penalty,
                AttributeModifier.Operation.MULTIPLY_TOTAL
        ));
    }

    /** The fraction of movement speed the player is losing right now, 0 when the mod leaves them alone. */
    public static double currentMovementPenalty(Player player, WeightSnapshot snapshot) {
        return WeightManager.shouldAffect(player) ? calculateMovementPenalty(player, snapshot) : 0.0D;
    }

    private static double calculateMovementPenalty(Player player, WeightSnapshot snapshot) {
        double maxPenalty = EncumbranceConfig.MAX_MOVEMENT_PENALTY.get();
        double penalty = maxPenalty * snapshot.penaltyRatio();

        if (EncumbranceConfig.REALISM_MODE.get() && player.isSprinting()) {
            penalty *= EncumbranceConfig.REALISM_SPRINT_PENALTY_MULTIPLIER.get();
            maxPenalty = Math.max(maxPenalty, EncumbranceConfig.REALISM_MAX_SPRINT_PENALTY.get());
        }

        return Math.max(0.0D, Math.min(maxPenalty, penalty));
    }

    private static float calculateJumpPenalty(WeightSnapshot snapshot) {
        if (!EncumbranceConfig.REALISM_MODE.get()) {
            return 0.0F;
        }
        return (float) (EncumbranceConfig.REALISM_MAX_JUMP_PENALTY.get() * snapshot.penaltyRatio());
    }

    private static void syncJumpPenalty(Player player, float penalty) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        Float previous = SENT_JUMP_PENALTIES.put(player.getUUID(), penalty);
        if (previous == null || previous != penalty) {
            EncumbranceNetwork.sendJumpPenalty(serverPlayer, penalty);
        }
    }

    private static void applyRealismHungerDrain(Player player, WeightSnapshot snapshot) {
        if (!EncumbranceConfig.REALISM_MODE.get()
                || !EncumbranceConfig.REALISM_ENABLE_HUNGER_DRAIN.get()
                || !player.isSprinting()
                || !WeightManager.shouldUpdate(player)) {
            return;
        }

        float exhaustion = (float) (EncumbranceConfig.REALISM_HUNGER_EXHAUSTION.get() * snapshot.penaltyRatio());
        if (exhaustion > 0.0F) {
            player.causeFoodExhaustion(exhaustion);
        }
    }

    private static void cleanupPlayer(Player player) {
        if (!player.level().isClientSide()) {
            AttributeInstance movementSpeed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (movementSpeed != null) {
                removeMovementPenalty(movementSpeed);
            }
            WeightManager.clearCachedSnapshot(player);
        }
    }

    private static void removeMovementPenalty(AttributeInstance movementSpeed) {
        movementSpeed.removeModifier(ENCUMBRANCE_SPEED_MODIFIER_ID);
    }
}
