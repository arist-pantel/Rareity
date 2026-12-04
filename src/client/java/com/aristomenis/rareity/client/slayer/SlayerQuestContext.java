package com.aristomenis.rareity.client.slayer;

import java.util.List;
import java.util.regex.Pattern;

/** Short-lived quest evidence, used only to disambiguate shared Paragon Shards. */
public final class SlayerQuestContext {
    public enum Type { REVENANT, TARANTULA, OTHER, UNKNOWN }
    private static final Pattern INVISIBLE = Pattern.compile("\\p{Cf}");
    private static final long RECENT_MS = 1_500, COMPLETION_MS = 3_000;
    private static final Pattern REV = Pattern.compile("(?i)^(?:Revenant|Atoned) Horror(?: [IVX]+)?$");
    private static final Pattern TARA = Pattern.compile(
            "(?i)^(?:(?:Tarantula|Primordial) Broodfather|Conjoined Brood)(?: [IVX]+)?$");
    private static final Pattern OTHER = Pattern.compile(
            "(?i)^(?:Sven Packmaster|Voidgloom Seraph|Inferno Demonlord|(?:Riftstalker )?Bloodfiend)(?: [IVX]+)?$");
    private Type current = Type.UNKNOWN, completed = Type.UNKNOWN;
    private long seenAt = Long.MIN_VALUE, completedAt = Long.MIN_VALUE;

    public static Type identify(List<String> lines) {
        Type found = Type.UNKNOWN;
        for (String raw : lines) {
            String text = INVISIBLE.matcher(SlayerDropMessages.clean(raw)).replaceAll("").strip();
            Type type = REV.matcher(text).matches() ? Type.REVENANT
                    : TARA.matcher(text).matches() ? Type.TARANTULA
                    : OTHER.matcher(text).matches() ? Type.OTHER : Type.UNKNOWN;
            if (type == Type.UNKNOWN) continue;
            if (found != Type.UNKNOWN && found != type) return Type.OTHER;
            found = type;
        }
        return found;
    }

    public void sample(List<String> lines, long now) {
        Type seen = identify(lines);
        if (seen != Type.UNKNOWN) {
            if (seen != current) { completed = Type.UNKNOWN; completedAt = Long.MIN_VALUE; }
            current = seen;
            seenAt = now;
        } else if (!recent(now, seenAt, RECENT_MS)) {
            current = Type.UNKNOWN;
        }
    }

    public void message(String text, long now) {
        if (text.equals("SLAYER QUEST COMPLETE!")) {
            completed = recent(now, seenAt, RECENT_MS) ? current : Type.UNKNOWN;
            completedAt = now;
        } else if (text.equals("SLAYER QUEST STARTED!") || text.equals("SLAYER QUEST FAILED!")) {
            clear();
        }
    }

    public Type type(long now) {
        if (recent(now, seenAt, RECENT_MS)) return current;
        return recent(now, completedAt, COMPLETION_MS) ? completed : Type.UNKNOWN;
    }

    private static boolean recent(long now, long timestamp, long duration) {
        return timestamp != Long.MIN_VALUE && now >= timestamp && now - timestamp <= duration;
    }

    public void clear() {
        current = completed = Type.UNKNOWN;
        seenAt = completedAt = Long.MIN_VALUE;
    }
}
