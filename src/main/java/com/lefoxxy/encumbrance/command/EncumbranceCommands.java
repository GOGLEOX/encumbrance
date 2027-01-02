package com.lefoxxy.encumbrance.command;

import com.lefoxxy.encumbrance.config.EncumbranceConfig;
import com.lefoxxy.encumbrance.event.PlayerMovementHandler;
import com.lefoxxy.encumbrance.weight.WeightManager;
import com.lefoxxy.encumbrance.weight.WeightSnapshot;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.config.ConfigTracker;

public final class EncumbranceCommands {
    private EncumbranceCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("encumbrance")
                .then(Commands.literal("weight")
                        .executes(context -> showWeight(context.getSource())))
                .then(Commands.literal("reload")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> reload(context.getSource()))));
    }

    private static int showWeight(CommandSourceStack source) {
        ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (Exception exception) {
            source.sendFailure(Component.literal("Only players can check carried weight."));
            return 0;
        }

        WeightSnapshot snapshot = WeightManager.getOrUpdateSnapshot(player);
        int penaltyPercent = (int) Math.round(PlayerMovementHandler.currentMovementPenalty(player, snapshot) * 100.0D);

        source.sendSuccess(() -> Component.literal("Weight: ")
                .append(Component.literal(format(snapshot.currentWeight())).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" / "))
                .append(Component.literal(format(snapshot.maxWeightBeforePenalty())).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" | Full slowdown at: "))
                .append(Component.literal(format(snapshot.fullPenaltyWeight())).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" | Penalty: "))
                .append(Component.literal(penaltyPercent + "%").withStyle(penaltyPercent > 0 ? ChatFormatting.RED : ChatFormatting.GREEN)), false);
        return 1;
    }

    private static int reload(CommandSourceStack source) {
        if (!EncumbranceConfig.reload(ConfigTracker.INSTANCE.fileMap().get(EncumbranceConfig.FILE_NAME))) {
            source.sendFailure(Component.literal("Could not read encumbrance-common.toml, so the old settings stay. The server log has the reason."));
            return 0;
        }
        WeightManager.clearAllCachedSnapshots();
        source.sendSuccess(() -> Component.literal("Encumbrance config reloaded and weight cache cleared."), true);
        return 1;
    }

    private static String format(double value) {
        return String.format("%.1f", value);
    }
}
