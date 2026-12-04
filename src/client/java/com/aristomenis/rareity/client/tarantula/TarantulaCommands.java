package com.aristomenis.rareity.client.tarantula;

import com.aristomenis.rareity.client.animation.AnimationManager;
import com.aristomenis.rareity.client.animation.TarantulaAnimation;
import com.aristomenis.rareity.client.slayer.SlayerDropDetector;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

public final class TarantulaCommands {
    private TarantulaCommands() {}

    public static LiteralArgumentBuilder<FabricClientCommandSource> tests(AnimationManager manager) {
        var root = ClientCommands.literal("tarantula")
                .executes(context -> preview(manager, TarantulaDrop.PRIMORDIAL_EYE, context.getSource()));
        for (TarantulaDrop drop : TarantulaDrop.values()) {
            root.then(ClientCommands.literal(drop.command)
                    .executes(context -> preview(manager, drop, context.getSource())));
        }
        return root;
    }

    private static int preview(AnimationManager manager, TarantulaDrop drop,
                               FabricClientCommandSource source) {
        if (source.getClient().player == null || source.getClient().level == null) {
            source.sendError(Component.literal("Join a world first."));
            return 0;
        }
        var missing = TarantulaClip.missingPages();
        if (!missing.isEmpty()) {
            source.sendError(Component.literal("Missing Tarantula sheets: "
                    + String.join(", ", missing) + ". Check src/main/resources/assets/rareity/"));
            return 0;
        }
        if (drop == TarantulaDrop.FLY_SWATTER && !TarantulaRewards.flyTexturePresent()) {
            source.sendError(Component.literal("Missing assets/rareity/textures/tarantula/rewards/fly_swatter.png"));
            return 0;
        }
        TarantulaClip.preload();
        manager.play(new TarantulaAnimation(drop));
        return 1;
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> tools(AnimationManager manager) {
        var replay = ClientCommands.literal("replay");
        for (TarantulaDrop drop : TarantulaDrop.values()) {
            replay.then(ClientCommands.literal(drop.command).executes(context -> {
                context.getSource().sendFeedback(Component.literal(SlayerDropDetector.replayTarantula(manager, drop)));
                return 1;
            }));
        }
        var debug = ClientCommands.literal("debug");
        debug.then(ClientCommands.literal("on").executes(context -> {
            context.getSource().sendFeedback(Component.literal(SlayerDropDetector.debug(true)));
            return 1;
        }));
        debug.then(ClientCommands.literal("off").executes(context -> {
            context.getSource().sendFeedback(Component.literal(SlayerDropDetector.debug(false)));
            return 1;
        }));
        return ClientCommands.literal("tarantula")
                .then(replay)
                .then(debug)
                .then(ClientCommands.literal("status").executes(context -> {
                    context.getSource().sendFeedback(Component.literal(TarantulaClip.status()
                            + "; " + SlayerDropDetector.status()));
                    return 1;
                }))
                .then(ClientCommands.literal("textures").executes(context -> {
                    var source = context.getSource();
                    if (source.getClient().player == null || source.getClient().level == null) {
                        source.sendError(Component.literal("Join a world first."));
                        return 0;
                    }
                    for (TarantulaDrop drop : TarantulaDrop.values()) {
                        TarantulaRewards.warm(drop);
                        source.sendFeedback(Component.literal(drop.displayName + ": "
                                + TarantulaRewards.status(drop)));
                    }
                    return 1;
                }));
    }
}