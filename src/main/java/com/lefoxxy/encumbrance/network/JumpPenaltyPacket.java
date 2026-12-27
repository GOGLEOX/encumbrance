package com.lefoxxy.encumbrance.network;

import com.lefoxxy.encumbrance.client.ClientJumpPenalty;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record JumpPenaltyPacket(float penalty) {
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeFloat(penalty);
    }

    public static JumpPenaltyPacket decode(FriendlyByteBuf buffer) {
        return new JumpPenaltyPacket(buffer.readFloat());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> ClientJumpPenalty.set(penalty));
        context.get().setPacketHandled(true);
    }
}
