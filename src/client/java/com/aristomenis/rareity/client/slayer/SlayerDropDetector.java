package com.aristomenis.rareity.client.slayer;

import com.aristomenis.rareity.client.animation.*;
import com.aristomenis.rareity.client.revenant.*;
import com.aristomenis.rareity.client.tarantula.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.PlayerTeam;
import org.slf4j.LoggerFactory;
import java.util.*;

/** One system-message listener for Rev and Tara. Never sends a server command. */
public final class SlayerDropDetector {
    private static final SlayerQuestContext QUEST = new SlayerQuestContext();
    private static final Set<DropAnimation> LIVE = new HashSet<>();
    private static final Map<String, Long> COUNTS = new HashMap<>();
    private static Component originalMessage;
    private static Object world;
    private static boolean registered, debug;
    private static int tick;
    private static String lastNotice = "Waiting for a slayer rare-drop notice";

    private SlayerDropDetector() {}
    private static long now() { return System.nanoTime() / 1_000_000; }

    public static void register(AnimationManager manager) {
        if (registered) return;
        registered = true;
        // Capture before MODIFY_GAME; GAME and GAME_CANCELED are exclusive per packet.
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
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            syncWorld(manager);
            if (++tick % 5 == 0 && onHypixel(client)) sampleQuest(client);
            LIVE.removeIf(animation -> !manager.contains(animation));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            clearLive(manager);
            world = null;
            originalMessage = null;
            COUNTS.clear();
            lastNotice = "Waiting for a slayer rare-drop notice";
        });
    }

    private static void observe(AnimationManager manager, Component component, boolean overlay) {
        if (overlay) return;
        String raw = component.getString();
        if (raw.length() > 512 || raw.indexOf('\n') >= 0 || raw.indexOf('\r') >= 0
                || (!raw.contains("DROP!") && !raw.contains("SLAYER QUEST "))) return;
        var client = Minecraft.getInstance();
        if (!onHypixel(client)) return;
        syncWorld(manager);
        sampleQuest(client);
        String text = SlayerDropMessages.clean(raw);
        if (text.startsWith("SLAYER QUEST ")) {
            QUEST.message(text, now());
            return;
        }
        lastNotice = dispatch(manager, text, QUEST.type(now()), false);
        if (debug) LoggerFactory.getLogger("rareity").info("[Slayer] {} | {}", lastNotice, text);
    }

    private static String dispatch(AnimationManager manager, String text,
                                   SlayerQuestContext.Type type, boolean replay) {
        var notice = SlayerDropMessages.parse(text);
        if (notice == null) return "Unrecognized rare-drop message";
        var reward = SlayerDropRouter.route(notice, type);
        if (reward == null) {
            return notice.itemName().equalsIgnoreCase("Paragon Shard")
                    ? "Paragon Shard ignored: quest is " + type
                    : "Unlisted item: " + notice.itemName();
        }

        boolean tara = reward.tarantula() != null;
        String name = tara ? reward.tarantula().displayName : reward.revenant().displayName;
        String label = name + " x" + notice.quantity();
        if (!replay) COUNTS.merge(name, (long) notice.quantity(), Long::sum);

        var missing = tara ? TarantulaClip.missingPages() : RevenantClip.missingPages();
        if (!missing.isEmpty()) return label + " matched; missing " + missing.size() + " video sheets";
        if (tara && reward.tarantula() == TarantulaDrop.FLY_SWATTER
                && !TarantulaRewards.flyTexturePresent()) {
            return label + " matched; missing official Fly Swatter PNG";
        }
        DropAnimation animation = tara
                ? new TarantulaAnimation(reward.tarantula(), notice.quantity())
                : new RevenantAnimation(reward.revenant());
        if (replay) manager.play(animation);
        else {
            manager.enqueue(animation);
            if (!manager.contains(animation)) return label + " matched; animation queue full";
            LIVE.add(animation);
        }
        return label + " matched; " + (tara ? "Tara" : "Rev")
                + " animation " + (replay ? "started" : "queued");
    }

    public static String replay(AnimationManager manager, RevenantDrop drop) {
        return replayText(manager, drop.displayName, SlayerQuestContext.Type.REVENANT);
    }
    public static String replayTarantula(AnimationManager manager, TarantulaDrop drop) {
        return replayText(manager, drop.displayName, SlayerQuestContext.Type.TARANTULA);
    }
    private static String replayText(AnimationManager manager, String name, SlayerQuestContext.Type type) {
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return "Join a world first.";
        return "Local replay: " + dispatch(manager,
                "VERY RARE DROP! (" + name + ") (+210 ✯ Magic Find)", type, true);
    }

    private static void sampleQuest(Minecraft client) {
        List<String> lines = new ArrayList<>();
        var scoreboard = client.level.getScoreboard();
        var sidebar = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (sidebar != null) {
            for (var score : scoreboard.listPlayerScores(sidebar)) {
                if (score.isHidden()) continue;
                var team = scoreboard.getPlayersTeam(score.owner());
                lines.add(PlayerTeam.formatNameForTeam(team, score.ownerName()).getString());
            }
        }
        // Prefer the sidebar. Tab entries are a fallback for customized scoreboards.
        if (SlayerQuestContext.identify(lines) == SlayerQuestContext.Type.UNKNOWN
                && client.getConnection() != null) {
            List<String> tab = new ArrayList<>();
            for (var player : client.getConnection().getOnlinePlayers()) {
                var display = player.getTabListDisplayName();
                if (display != null) tab.addAll(Arrays.asList(display.getString().split("\n")));
            }
            if (SlayerQuestContext.identify(tab) != SlayerQuestContext.Type.UNKNOWN) lines = tab;
        }
        QUEST.sample(lines, now());
    }

    private static boolean onHypixel(Minecraft client) {
        var server = client.getCurrentServer();
        if (server == null || client.level == null || client.player == null) return false;
        String host = server.ip.toLowerCase(Locale.ROOT).split(":", 2)[0];
        return host.equals("hypixel.net") || host.endsWith(".hypixel.net");
    }
    private static void syncWorld(AnimationManager manager) {
        Object current = Minecraft.getInstance().level;
        if (current != world) {
            clearLive(manager);
            world = current;
        }
    }
    private static void clearLive(AnimationManager manager) {
        for (var animation : LIVE) manager.cancel(animation);
        LIVE.clear();
        QUEST.clear();
    }

    public static String status() {
        if (!registered) return "Slayer listener NOT REGISTERED: check RareityClient.java";
        StringJoiner counts = new StringJoiner(", ");
        COUNTS.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry -> counts.add(entry.getKey() + ": " + entry.getValue()));
        return (onHypixel(Minecraft.getInstance()) ? "Listening on Hypixel" : "Live listening requires Hypixel")
                + "; quest: " + QUEST.type(now()) + "; session matched drops: "
                + (COUNTS.isEmpty() ? "none" : counts) + "; " + lastNotice;
    }
    public static String debug(boolean enabled) {
        debug = enabled;
        return "Shared Rev/Tara drop logging " + (enabled ? "enabled (latest.log)." : "disabled.");
    }
}
