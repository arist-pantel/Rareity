package com.aristomenis.rareity.client.command;

import com.aristomenis.rareity.client.animation.AnimationManager;
import com.aristomenis.rareity.client.animation.FishingFestivalAnimation;
import com.aristomenis.rareity.client.detection.FishingDropDetector;
import com.aristomenis.rareity.client.detection.FishingDropMessages;
import com.aristomenis.rareity.client.reward.*;
import com.aristomenis.rareity.client.texture.RodTextures;
import com.aristomenis.rareity.client.corpse.CorpseCommands;
import com.aristomenis.rareity.client.scatha.ScathaCommands;
import com.aristomenis.rareity.client.ghost.GhostCommands;
import com.aristomenis.rareity.client.revenant.RevenantCommands;
import com.aristomenis.rareity.client.tarantula.TarantulaCommands;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;

import com.aristomenis.rareity.client.settings.AnimationSettings;
import com.aristomenis.rareity.client.settings.SettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class RareityCommands {

    private RareityCommands() {
    }

    public static void register(AnimationManager manager, AnimationSettings settings) {
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, context) -> {
                    var test = ClientCommands.literal("test")
                            .executes(command -> {
                                manager.play(
                                        new FishingFestivalAnimation(
                                                FishingDrop.TOOTH
                                        )
                                );

                                return 1;
                            });

                    for (FishingDrop drop : FishingDrop.values()) {
                        test.then(
                                ClientCommands.literal(drop.command)
                                        .executes(command -> {
                                            manager.play(
                                                    new FishingFestivalAnimation(
                                                            drop
                                                    )
                                            );

                                            return 1;
                                        })
                        );
                    }
                    test.then(CorpseCommands.tests(manager));
                    test.then(ScathaCommands.tests(manager));
                    test.then(GhostCommands.tests(manager));
                    test.then(RevenantCommands.tests(manager));
                    test.then(TarantulaCommands.tests(manager));
                    var replay = ClientCommands.literal("replay");

                    for (FishingDrop drop : FishingDrop.values()) {
                        replay.then(
                                ClientCommands.literal(drop.command)
                                        .executes(command -> {
                                            FishingDropDetector.replay(drop);

                                            command.getSource().sendFeedback(
                                                    Component.literal(
                                                            "Local detector replay queued; "
                                                                    + "no server message was sent."
                                                    )
                                            );

                                            return 1;
                                        })
                        );
                    }

                    var drops = ClientCommands.literal("drops")
                            .then(
                                    ClientCommands.literal("status")
                                            .executes(command -> {
                                                command.getSource().sendFeedback(
                                                        Component.literal(
                                                                FishingDropDetector.status()
                                                        )
                                                );

                                                return 1;
                                            })
                            )
                            .then(
                                    ClientCommands.literal("selftest")
                                            .executes(command -> {
                                                command.getSource().sendFeedback(
                                                        Component.literal(
                                                                FishingDropMessages.selfTest()
                                                        )
                                                );

                                                return 1;
                                            })
                            )
                            .then(replay);

                    dispatcher.register(
                            ClientCommands.literal("rareity")
                                    .then(test)
                                    .then(ClientCommands.literal("settings").executes(command -> {
                                        Minecraft client = Minecraft.getInstance();
                                        client.schedule(() -> client.gui.setScreen(new SettingsScreen(manager, settings)));
                                        return 1;
                                    }))
                                    .then(drops)
                                    .then(CorpseCommands.tools())
                                    .then(ScathaCommands.tools())
                                    .then(GhostCommands.tools())
                                    .then(RevenantCommands.tools(manager))
                                    .then(TarantulaCommands.tools(manager))
                                    .then(
                                            ClientCommands.literal("textures")
                                                    .executes(command -> {
                                                        command.getSource().sendFeedback(
                                                                Component.literal(
                                                                        RodTextures.status()
                                                                                + "; "
                                                                                + FishingRewardAssets.status()
                                                                )
                                                        );

                                                        return 1;
                                                    })
                                    )
                                    .then(
                                            ClientCommands.literal("prices")
                                                    .executes(command -> {
                                                        FishingPrices.refreshIfNeeded();

                                                        command.getSource().sendFeedback(
                                                                Component.literal(
                                                                        FishingPrices.status()
                                                                )
                                                        );

                                                        for (FishingDrop drop :
                                                                FishingDrop.values()) {
                                                            command.getSource().sendFeedback(
                                                                    Component.literal(
                                                                            drop.displayName
                                                                                    + ": "
                                                                                    + FishingPrices.line(drop)
                                                                    )
                                                            );
                                                        }

                                                        return 1;
                                                    })
                                    )
                    );
                }
        );
    }
}
