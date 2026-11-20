package com.aristomenis.rareity.client.slayer;

import com.aristomenis.rareity.client.animation.AnimationManager;
import com.aristomenis.rareity.client.animation.RevenantAnimation;
import com.aristomenis.rareity.client.revenant.RevenantClip;
import com.aristomenis.rareity.client.revenant.RevenantDrop;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.PlayerTeam;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

public final class SlayerDropDetector {
    private static final Logger LOGGER = LoggerFactory.getLogger("rareity");
    private static final long COMPLETION_GRACE_NANOS = TimeUnit.SECONDS.toNanos(3);
    private static final Pattern REVENANT_QUEST = Pattern.compile(
            "(?i)^(?:Revenant|Atoned) Horror(?: [IVX]+)?$");
    private static final Map<String, RevenantDrop> REVENANT_DROPS = new HashMap<>();

    static {
        for (RevenantDrop drop : RevenantDrop.values()) {
            REVENANT_DROPS.put(SlayerDropMessages.itemKey(drop.displayName), drop);
        }
    }

    private static Component originalMessage;
    private static Object world;
    private static long revenantCompletion;
    private static int liveMatches;
    private static boolean debug;
    private static String lastNotice = "Waiting for a Revenant drop";

    private SlayerDropDetector() {}

    public static void register(AnimationManager manager) {
        // Save the original before chat mods rewrite it; observe once after Fabric's allow phase.
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            originalMessage = overlay ? null : message;
            return true;
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            Component original = originalMessage;
            originalMessage = null;
            observe(manager, original != null ? original : message, overlay);
        });
        ClientReceiveMessageEvents.GAME_CANCELED.register((message, overlay) -> {
            originalMessage = null;
            observe(manager, message, overlay);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            originalMessage = null;
            world = null;
            revenantCompletion = 0;
            liveMatches = 0;
            lastNotice = "Waiting for a Revenant drop";
        });
    }

    private static void observe(AnimationManager manager, Component message, boolean overlay) {
        if (overlay) return;
        String raw = message.getString();
        if (raw.length() > 512 || raw.indexOf('\n') >= 0 || raw.indexOf('\r') >= 0
                || (!raw.contains("DROP!") && !raw.contains("SLAYER QUEST "))) return;

        var client = Minecraft.getInstance();
        if (!onHypixel(client)) return;
        if (client.level != world) {
            world = client.level;
            revenantCompletion = 0;
        }

        String text = SlayerDropMessages.clean(raw);
        if (text.startsWith("SLAYER QUEST ")) {
            // Short fallback if the sidebar disappears immediately after completion.
            revenantCompletion = text.equals("SLAYER QUEST COMPLETE!")
                    && revenantQuestOnSidebar(client) ? System.nanoTime() : 0;
            return;
        }

        String result = dispatch(manager, text, () -> revenantQuestOnSidebar(client)
                        || (revenantCompletion != 0 && System.nanoTime() - revenantCompletion < COMPLETION_GRACE_NANOS),
                false);
        if (result != null) {
            lastNotice = result;
            if (debug) LOGGER.info("[Slayer] {} | {}", result, text);
        } else if (debug) {
            LOGGER.info("[Slayer] Unhandled notice: {}", text);
        }
    }

    /** Replay a local fixture through the same parser and reward dispatch, outside Hypixel too. */
    public static String replay(AnimationManager manager, RevenantDrop drop) {
        if (Minecraft.getInstance().level == null || Minecraft.getInstance().player == null) {
            return "Join a world first.";
        }
        String result = dispatch(manager,
                "VERY RARE DROP! (" + drop.displayName + ") (+210 ✯ Magic Find)",
                () -> true, true);
        return result == null ? "Replay did not match: " + drop.displayName : "Replay: " + result;
    }

    private static String dispatch(AnimationManager manager, String text,
                                   BooleanSupplier revenantQuest, boolean replay) {
        var notice = SlayerDropMessages.parse(text);
        if (notice == null) return null;

        // Future slayers can route the parsed item through their own allowlists here.
        var drop = REVENANT_DROPS.get(SlayerDropMessages.itemKey(notice.itemName()));
        if (drop == null) return null;
        if (drop == RevenantDrop.PARAGON && !revenantQuest.getAsBoolean()) {
            return "Paragon Shard ignored: no Revenant quest evidence";
        }

        if (!replay) liveMatches++;
        String matched = drop.displayName + " x" + notice.quantity();
        var missing = RevenantClip.missingPages();
        if (!missing.isEmpty()) return matched + " matched; missing " + missing.size() + " video sheets";

        var animation = new RevenantAnimation(drop);
        if (replay) {
            RevenantClip.preload();
            manager.play(animation);
        } else {
            manager.enqueue(animation);
            if (!manager.contains(animation)) return matched + " matched; animation queue full";
        }
        return matched + " matched; animation " + (replay ? "started" : "queued");
    }

    private static boolean onHypixel(Minecraft client) {
        var server = client.getCurrentServer();
        if (server == null || client.level == null || client.player == null) return false;
        String host = server.ip.toLowerCase(Locale.ROOT).split(":", 2)[0];
        return host.equals("hypixel.net") || host.endsWith(".hypixel.net");
    }

    private static boolean revenantQuestOnSidebar(Minecraft client) {
        var scoreboard = client.level.getScoreboard();
        var sidebar = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (sidebar == null) return false;
        for (var score : scoreboard.listPlayerScores(sidebar)) {
            if (score.isHidden()) continue;
            var team = scoreboard.getPlayersTeam(score.owner());
            String line = PlayerTeam.formatNameForTeam(team, score.ownerName()).getString();
            if (REVENANT_QUEST.matcher(SlayerDropMessages.clean(line)).matches()) return true;
        }
        return false;
    }

    public static String status() {
        return (onHypixel(Minecraft.getInstance()) ? "Listening on Hypixel" : "Live listening requires Hypixel")
                + "; live matches this connection: " + liveMatches + "; " + lastNotice;
    }

    public static String debug(boolean enabled) {
        debug = enabled;
        return "Slayer drop logging " + (enabled ? "enabled (see latest.log)." : "disabled.");
    }
}
