package ru.app.classification.util;

import java.util.Locale;
import java.util.regex.Pattern;

/** Brings post text and dictionary entries to one form so they can be compared. */
public final class TextNormalizer {

    // Telegram posts are full of non-breaking and thin spaces, which a plain " " in a phrase would not match.
    private static final Pattern WHITESPACE = Pattern.compile("[\\s\\u00A0\\u2009\\u202F]+");

    private TextNormalizer() {
    }

    public static String normalize(String text) {
        String lower = text.toLowerCase(Locale.ROOT).replace('ё', 'е');
        return WHITESPACE.matcher(lower).replaceAll(" ").trim();
    }
}
