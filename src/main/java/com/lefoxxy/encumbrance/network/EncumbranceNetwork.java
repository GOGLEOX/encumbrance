package com.lefoxxy.encumbrance.network;

import com.lefoxxy.encumbrance.EncumbranceMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class EncumbranceNetwork {
    private static final String PROTOCOL = "1";

    // Any version is accepted, including none, so players on 0.1.0 can still join and the other way around.
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(EncumbranceMod.MOD_ID, "main"),
            () -> PROTOCOL,
            version -> true,
            version -> true
    );

    private EncumbranceNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, JumpPenaltyPacket.class, JumpPenaltyPacket::encode, JumpPenaltyPacket::decode,
                JumpPenaltyPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendJumpPenalty(ServerPlayer player, float penalty) {
        if (CHANNEL.isRemotePresent(player.connection.connection)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new JumpPenaltyPacket(penalty));
        }
    }
}
