package ru.app.classification.dto;

import ru.app.classification.util.TextNormalizer;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * One group of signals from {@code event-scoring.yaml}. A group adds its
 * weight to a post's score once, however many of its patterns match —
 * otherwise a long post would win on length alone.
 */
public record EventSignalGroup(String name, int weight, List<Pattern> patterns) {

    // A stem must start a word: "билет" matches "билеты" but not "абилет".
    private static final String WORD_START = "(?<![\\p{L}\\p{N}])";

    public EventSignalGroup {
        patterns = List.copyOf(patterns);
    }

    /**
     * @param stems   word beginnings or phrases, matched at a word start after
     *                {@link TextNormalizer#normalize}; write them lowercase with "е" for "ё"
     * @param regexes raw regular expressions for what stems can't express (a time of day)
     */
    public static EventSignalGroup of(String name, int weight, List<String> stems, List<String> regexes) {
        List<Pattern> patterns = new ArrayList<>();
        for (String stem : stems) {
            patterns.add(Pattern.compile(WORD_START + Pattern.quote(TextNormalizer.normalize(stem))));
        }
        for (String regex : regexes) {
            patterns.add(Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
        }
        return new EventSignalGroup(name, weight, patterns);
    }

    public boolean matches(String normalizedText) {
        for (Pattern pattern : patterns) {
            if (pattern.matcher(normalizedText).find()) {
                return true;
            }
        }
        return false;
    }
}
