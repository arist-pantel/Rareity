package com.aristomenis.rareity.client;

import com.aristomenis.rareity.client.animation.AnimationManager;
import com.aristomenis.rareity.client.corpse.*;
import com.aristomenis.rareity.client.ghost.GhostAssets;
import com.aristomenis.rareity.client.ghost.GhostDetector;
import com.aristomenis.rareity.client.scatha.ScathaAssets;
import com.aristomenis.rareity.client.scatha.ScathaDetector;
import com.aristomenis.rareity.client.command.RareityCommands;
import com.aristomenis.rareity.client.item.RodCache;
import com.aristomenis.rareity.client.reward.FishingPrices;
import com.aristomenis.rareity.client.reward.FishingRewardAssets;
import com.aristomenis.rareity.client.texture.RodTextures;
import com.aristomenis.rareity.client.detection.FishingDropDetector;

import com.aristomenis.rareity.client.settings.AnimationSettings;
import com.aristomenis.rareity.client.settings.SettingsScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import net.minecraft.resources.Identifier;

public class RareityClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		com.aristomenis.rareity.client.revenant.RevenantClip.initialize();
		com.aristomenis.rareity.client.tarantula.TarantulaClip.initialize();
		RodTextures.initialize();
		FishingPrices.initialize();
		CorpsePrices.initialize();
		RodCache.register();

		AnimationSettings settings = new AnimationSettings();
		AnimationManager manager = new AnimationManager(settings);
		SettingsScreen.registerKey(manager, settings);

		HudElementRegistry.attachElementBefore(
				VanillaHudElements.CHAT,
				Identifier.fromNamespaceAndPath(
						"rareity",
						"drop_overlay"
				),
				manager::render
		);

		RareityCommands.register(manager, settings);
		FishingDropDetector.register(manager);
		CorpseDropDetector.register(manager);
		ScathaDetector.register(manager);
		GhostDetector.register(manager);
		com.aristomenis.rareity.client.slayer.SlayerDropDetector.register(manager);

		ClientLifecycleEvents.CLIENT_STOPPING.register(
				client -> {
					settings.save();
					RodTextures.close();
					FishingRewardAssets.close();
					FishingPrices.close();
					CorpsePrices.close();
					CorpseTextures.close();
					ScathaAssets.close();
					GhostAssets.close();
				}
		);
	}
}
