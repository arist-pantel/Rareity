package com.aristomenis.rareity.client.tarantula;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class TarantulaRewards {
    private static final Map<TarantulaDrop, ItemStack> ITEMS = new EnumMap<>(TarantulaDrop.class);
    private static final Map<TarantulaDrop, CompletableFuture<Optional<PlayerSkin>>> SKINS =
            new EnumMap<>(TarantulaDrop.class);
    private static final Identifier FLY_TEXTURE = Identifier.fromNamespaceAndPath(
            "rareity", "textures/tarantula/rewards/fly_swatter.png");
    private TarantulaRewards() {}

    public static boolean flyTexturePresent() {
        var resources = Minecraft.getInstance().getResourceManager();
        return resources.getResource(FLY_TEXTURE).isPresent()
                && resources.getResource(Identifier.fromNamespaceAndPath(
                "rareity", "items/tarantula_fly_swatter.json")).isPresent()
                && resources.getResource(Identifier.fromNamespaceAndPath(
                "rareity", "models/item/tarantula_fly_swatter.json")).isPresent();
    }

    private static ItemStack item(TarantulaDrop drop) {
        return ITEMS.computeIfAbsent(drop, key -> {
            ItemStack stack;
            if (key == TarantulaDrop.FLY_SWATTER) {
                stack = new ItemStack(Items.PAPER);
                stack.set(DataComponents.ITEM_MODEL,
                        Identifier.fromNamespaceAndPath("rareity", "tarantula_fly_swatter"));
            } else if (key.skinHash == null) {
                stack = new ItemStack(Items.ROTTEN_FLESH);
            } else {
                String json = "{\"textures\":{\"SKIN\":{\"url\":\"https://textures.minecraft.net/texture/"
                        + key.skinHash + "\"}}}";
                String value = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
                var properties = new PropertyMap(ImmutableMultimap.of(
                        "textures", new Property("textures", value)));
                var profile = new GameProfile(UUID.nameUUIDFromBytes(
                        key.skinHash.getBytes(StandardCharsets.UTF_8)), "RareityReward", properties);
                stack = new ItemStack(Items.PLAYER_HEAD);
                stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
            }
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, key == TarantulaDrop.FLY_SWATTER);
            return stack;
        });
    }

    public static void warm(TarantulaDrop drop) {
        ItemStack stack = item(drop);
        if (drop.skinHash == null || SKINS.containsKey(drop)) return;
        var profile = stack.get(DataComponents.PROFILE);
        if (profile != null) SKINS.put(drop, Minecraft.getInstance().getSkinManager()
                .get(profile.partialProfile()));
    }

    private static boolean ready(TarantulaDrop drop) {
        if (drop.skinHash == null) return true;
        var future = SKINS.get(drop);
        return future != null && future.isDone() && !future.isCancelled()
                && !future.isCompletedExceptionally()
                && future.getNow(Optional.empty()).isPresent();
    }

    public static String status(TarantulaDrop drop) {
        if (drop.skinHash == null) return drop == TarantulaDrop.FLY_SWATTER
                ? (flyTexturePresent()
                ? "official Hypixel Fly Swatter PNG ready" : "missing official Fly Swatter PNG")
                : "SkyBlock base item: rotten flesh";
        var future = SKINS.get(drop);
        if (future == null) return "skin not requested";
        if (!future.isDone()) return "loading SkyBlock skin...";
        return ready(drop) ? "SkyBlock skin ready" : "skin unavailable; check connectivity/latest.log";
    }

    public static void render(GuiGraphicsExtractor graphics, TarantulaDrop drop,
                              int x, int y, float scale) {
        if (scale <= 0.01F) return;
        warm(drop);
        if (!ready(drop)) {
            var font = Minecraft.getInstance().font;
            var future = SKINS.get(drop);
            String message = future != null && !future.isDone()
                    ? "Loading texture..." : "Texture unavailable";
            graphics.text(font, message, x - font.width(message) / 2, y - 4, 0xFFFFFF55, true);
            return;
        }
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(x, y);
            graphics.pose().scale(scale, scale);
            graphics.item(item(drop), -8, -8);
        } finally { graphics.pose().popMatrix(); }
    }
}