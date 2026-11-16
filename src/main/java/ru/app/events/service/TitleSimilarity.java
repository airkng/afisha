package ru.app.events.service;

import org.springframework.stereotype.Component;
import ru.app.events.util.Words;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * How alike two titles are, from 0 (no words in common) to 1 (the same
 * words): the share of common words among all words of both titles.
 * <p>
 * Short words are ignored and Russian case endings are cut off, so that
 * "Зимнему книжному фестивалю" and "Зимний книжный фестиваль" count as
 * the same three words. The ending-cutting is deliberately crude; it only
 * has to make the forms of one word meet, not to produce real stems.
 */
@Component
public class TitleSimilarity {

    private static final int MIN_WORD_LENGTH = 4;
    private static final int MIN_STEM_LENGTH = 3;

    // Longest first: "ому" must be tried before "у".
    private static final List<String> ENDINGS = List.of(
            "ями", "ами", "ого", "его", "ому", "ему", "ыми", "ими",
            "ий", "ый", "ой", "ая", "яя", "ое", "ее", "ые", "ие", "ых", "их", "ым", "им", "ом", "ем",
            "ам", "ям", "ах", "ях", "ов", "ев", "ей", "ую", "юю",
            "а", "я", "ы", "и", "у", "ю", "е", "о", "ь", "й");

    public double between(String first, String second) {
        Set<String> a = stems(first);
        Set<String> b = stems(second);
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        Set<String> common = new HashSet<>(a);
        common.retainAll(b);
        int union = a.size() + b.size() - common.size();
        return (double) common.size() / union;
    }

    private Set<String> stems(String title) {
        Set<String> stems = new HashSet<>();
        for (String word : Words.of(title)) {
            if (word.length() >= MIN_WORD_LENGTH) {
                stems.add(stem(word));
            }
        }
        return stems;
    }

    private String stem(String word) {
        for (String ending : ENDINGS) {
            if (word.endsWith(ending) && word.length() - ending.length() >= MIN_STEM_LENGTH) {
                return word.substring(0, word.length() - ending.length());
            }
        }
        return word;
    }
}
