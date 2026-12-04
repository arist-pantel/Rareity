package com.aristomenis.rareity.client.slayer;

import com.aristomenis.rareity.client.revenant.RevenantDrop;
import com.aristomenis.rareity.client.tarantula.TarantulaDrop;
import java.util.HashMap;
import java.util.Map;

/** Pure routing logic shared by live messages and local replays. */
public final class SlayerDropRouter {
    private static final Map<String, RevenantDrop> REV = new HashMap<>();
    private static final Map<String, TarantulaDrop> TARA = new HashMap<>();
    static {
        for (var drop : RevenantDrop.values()) REV.put(SlayerDropMessages.itemKey(drop.displayName), drop);
        for (var drop : TarantulaDrop.values()) TARA.put(SlayerDropMessages.itemKey(drop.displayName), drop);
    }
    public record Reward(RevenantDrop revenant, TarantulaDrop tarantula, int quantity) {}
    private SlayerDropRouter() {}

    public static Reward route(SlayerDropMessages.Notice notice, SlayerQuestContext.Type quest) {
        String name = SlayerDropMessages.itemKey(notice.itemName());
        if (name.equals("paragon shard")) {
            return switch (quest) {
                case REVENANT -> new Reward(RevenantDrop.PARAGON, null, notice.quantity());
                case TARANTULA -> new Reward(null, TarantulaDrop.PARAGON_SHARD, notice.quantity());
                default -> null;
            };
        }
        // Accept the common British spelling without changing the server's canonical label.
        if (name.equals("shrivelled wasp")) name = "shriveled wasp";
        var tara = TARA.get(name);
        if (tara != null) return new Reward(null, tara, notice.quantity());
        var rev = REV.get(name);
        return rev == null ? null : new Reward(rev, null, notice.quantity());
    }
}
