package com.recipehub.common;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Small, dependency-free text helpers used for input sanitisation and slugs. */
public final class Text {
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\\n\\t]]");
    private static final Pattern MULTI_SPACE = Pattern.compile("[ \\t]+");
    private static final Pattern NON_SLUG = Pattern.compile("[^a-z0-9]+");
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");

    private Text() {}

    /** Trims, strips control characters (keeps newlines/tabs) and collapses runs of spaces. */
    public static String clean(String input) {
        if (input == null) return null;
        String s = CONTROL.matcher(input).replaceAll("");
        s = MULTI_SPACE.matcher(s).replaceAll(" ");
        return s.strip();
    }

    /** Like {@link #clean} but returns null for blank strings. */
    public static String cleanToNull(String input) {
        String s = clean(input);
        return s == null || s.isEmpty() ? null : s;
    }

    /** Normalised single-line form used for ingredient identity: "  Red  Onions " -> "red onions". */
    public static String normalizeName(String input) {
        if (input == null) return null;
        return clean(input).replace('\n', ' ').toLowerCase(Locale.ROOT);
    }

    public static String slugify(String input) {
        String s = Normalizer.normalize(input == null ? "" : input, Normalizer.Form.NFD);
        s = DIACRITICS.matcher(s).replaceAll("").toLowerCase(Locale.ROOT);
        s = NON_SLUG.matcher(s).replaceAll("-");
        s = s.replaceAll("(^-+|-+$)", "");
        if (s.length() > 140) s = s.substring(0, 140).replaceAll("-+$", "");
        return s.isEmpty() ? "recipe" : s;
    }

    /** Escapes LIKE wildcards so user input is matched literally. */
    public static String likeContains(String input) {
        String escaped = input.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }

    public static String truncate(String s, int max) {
        if (s == null || s.length() <= max) return s;
        return s.substring(0, Math.max(0, max - 1)).strip() + "…";
    }
}
