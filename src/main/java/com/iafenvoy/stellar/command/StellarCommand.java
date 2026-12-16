package com.iafenvoy.stellar.command;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.runtime.sky.SkyServer;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;

import static net.minecraft.commands.Commands.*;

public final class StellarCommand {
    private StellarCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return literal(Stellar.MOD_ID)
                .then(literal("universe")
                        .requires(source -> SkyServer.isOperator(source.getPlayer()))
                        .executes(context -> openUniverse(context.getSource())))
                .then(literal("profile")
                        .then(literal("list").executes(context -> listProfiles(context.getSource())))
                        .then(literal("get").executes(context -> getProfile(context.getSource())))
                        .then(literal("reset").requires(hasPermission(LEVEL_GAMEMASTERS))
                                .executes(context -> selectProfile(context.getSource(), "")))
                        .then(literal("set").requires(hasPermission(LEVEL_GAMEMASTERS))
                                .then(argument("id", IdentifierArgument.id())
                                        .suggests((context, builder) -> {
                                            SkyServer sky = SkyServer.current();
                                            return SharedSuggestionProvider.suggest(sky == null ? Set.of() : sky.availableProfileIds(), builder);
                                        })
                                        .executes(context -> selectProfile(context.getSource(), context.getArgument("id", Identifier.class).toString())))));
    }

    private static int openUniverse(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (!SkyServer.isOperator(player)) return 0;
        SkyServer sky = SkyServer.current();
        if (sky != null && sky.openAtlas(player)) return 1;
        source.sendFailure(Component.translatable("commands.stellar.empty"));
        return 0;
    }

    private static SkyServer activeSky(CommandSourceStack source) {
        SkyServer sky = SkyServer.current();
        if (sky != null && sky.activeProfile() != null) return sky;
        source.sendFailure(Component.translatable("commands.stellar.data_error"));
        return null;
    }

    private static int listProfiles(CommandSourceStack source) {
        SkyServer sky = activeSky(source);
        if (sky == null) return 0;
        source.sendSuccess(() -> Component.translatable("commands.stellar.list", String.join(", ", sky.availableProfileIds())), false);
        return 1;
    }

    private static int getProfile(CommandSourceStack source) {
        SkyServer sky = activeSky(source);
        if (sky == null) return 0;
        return showProfile(source, sky);
    }

    private static int selectProfile(CommandSourceStack source, String override) {
        SkyServer sky = activeSky(source);
        if (sky == null) return 0;
        if (!override.isEmpty() && !sky.availableProfileIds().contains(override)) {
            source.sendFailure(Component.translatable("commands.stellar.unknown", override));
            return 0;
        }
        try {
            sky.selectProfile(override);
            return showProfile(source, sky);
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.translatable("commands.stellar.failed", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    private static int showProfile(CommandSourceStack source, SkyServer sky) {
        MutableComponent message = Component.translatable("commands.stellar.active", sky.activeProfile());
        sky.dimensionBindings().forEach((dimension, binding) -> {
            Component body = binding.body() == null ? Component.translatable("gui.stellar.atlas.none") : Component.literal(binding.body());
            message.append("\n").append(Component.translatable("commands.stellar.binding", dimension, binding.system(), body));
        });
        String faults = sky.simulationFaults();
        if (!faults.isEmpty()) message.append("\n").append(Component.translatable("commands.stellar.fault", faults));
        source.sendSuccess(() -> message, false);
        return 1;
    }
}
