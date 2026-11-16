package ru.app.events.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Splits text into comparable words: lowercase, "ё" as "е", everything but letters and digits dropped. */
public final class Words {

    private Words() {
    }

    public static List<String> of(String text) {
        List<String> words = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        String lower = text.toLowerCase(Locale.ROOT).replace('ё', 'е');
        for (int i = 0; i < lower.length(); ) {
            int codePoint = lower.codePointAt(i);
            if (Character.isLetterOrDigit(codePoint)) {
                word.appendCodePoint(codePoint);
            } else if (word.length() > 0) {
                words.add(word.toString());
                word.setLength(0);
            }
            i += Character.charCount(codePoint);
        }
        if (word.length() > 0) {
            words.add(word.toString());
        }
        return words;
    }

    /** The words joined by single spaces — the form {@code VenueMatcher} searches in. */
    public static String joined(String text) {
        return String.join(" ", of(text));
    }
}
