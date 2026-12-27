package com.lefoxxy.encumbrance.client;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Players move themselves, so a lower jump has to be applied on their own client. */
public final class ClientJumpPenalty {
    private static float penalty;

    private ClientJumpPenalty() {
    }

    public static void set(float newPenalty) {
        penalty = Math.max(0.0F, Math.min(1.0F, newPenalty));
    }

    @SubscribeEvent
    public static void onLivingJump(LivingJumpEvent event) {
        if (penalty <= 0.0F || !(event.getEntity() instanceof Player player) || !player.isLocalPlayer()) {
            return;
        }

        // Jump height grows with the square of the launch speed.
        player.setDeltaMovement(player.getDeltaMovement().multiply(1.0D, Math.sqrt(1.0D - penalty), 1.0D));
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        penalty = 0.0F;
    }
}
