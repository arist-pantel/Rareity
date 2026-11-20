package com.aristomenis.rareity.client.slayer;

import java.util.Locale;
import java.util.regex.Pattern;

/** Shared grammar for local slayer drop notices. Each slayer owns its item list. */
public final class SlayerDropMessages {
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9a-fk-orx]");
    private static final Pattern SPACES = Pattern.compile("[\\p{Z}\\t]+");
    private static final Pattern HEADER = Pattern.compile(
            "(?i)^(?:(?:VERY |CRAZY )?RARE DROP|DYE DROP)!\\s+");
    private static final String COUNT = "[1-9][0-9]*(?:,[0-9]{3})*";
    private static final Pattern ITEM = Pattern.compile(
            "(?i)^(?:(" + COUNT + ")[x×] )?([^()!]+?)(?: [x×](" + COUNT + "))?!?$");
    private static final Pattern STAT_SUFFIX = Pattern.compile(
            "(?i)\\s*(?:\\([^()]*\\bMagic Find\\)|\\+[^()]*\\bMagic Find)$");

    private SlayerDropMessages() {}

    public record Notice(String itemName, int quantity) {}

    public static String clean(String text) {
        return SPACES.matcher(FORMATTING.matcher(text).replaceAll("")).replaceAll(" ").strip();
    }

    public static String itemKey(String text) {
        return text.toLowerCase(Locale.ROOT);
    }

    public static Notice parse(String text) {
        var header = HEADER.matcher(text);
        if (!header.find()) return null;

        String item = STAT_SUFFIX.matcher(text.substring(header.end())).replaceFirst("").strip();
        if (item.startsWith("(") && item.endsWith(")")) {
            item = item.substring(1, item.length() - 1).strip();
        }

        var match = ITEM.matcher(item);
        if (!match.matches()) return null;
        String prefix = match.group(1);
        String suffix = match.group(3);
        if (prefix != null && suffix != null) return null;
        try {
            int amount = prefix == null && suffix == null ? 1
                    : Integer.parseInt((prefix != null ? prefix : suffix).replace(",", ""));
            return new Notice(match.group(2).strip(), amount);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
