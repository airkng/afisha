package ru.app.events.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Makes a short title for an event out of the text of a post, which has
 * no title of its own.
 * <ul>
 *   <li>A headline typed in capitals ("ШАХМАТНЫЙ КЛУБ Пятница // 13 ноября…")
 *       becomes the title, in ordinary case.</li>
 *   <li>Otherwise the title is the first sentence, cut at {@value #MAX_LENGTH}
 *       characters. Leading emoji and rubric hashtags ("#Лекторий Как…")
 *       are dropped; a hashtag the sentence starts with
 *       ("#Резиденция на фестивале…") stays, without its sign.</li>
 * </ul>
 * The stored text has no line breaks (the parser flattens them), so a
 * title cannot simply be "the first line". Posts that open with a
 * lyrical passage get that passage as a title; the date, time and venue
 * shown next to it still say what the event is.
 */
@Component
public class EventTitleExtractor {

    static final int MAX_LENGTH = 120;
    private static final int MIN_SENTENCE_LENGTH = 12;
    private static final int MIN_HEADLINE_LETTERS = 8;
    private static final String ELLIPSIS = "…";

    public String extract(String text) {
        String cleaned = stripLeadingNoise(text.strip().replaceAll("\\s+", " "));
        if (cleaned.isEmpty()) {
            return "";
        }
        String headline = capitalHeadline(cleaned);
        String title = headline != null ? toSentenceCase(headline) : firstSentence(cleaned);
        return shorten(stripTrailingPunctuation(title));
    }

    /** Emoji, punctuation and rubric hashtags before the first word. */
    private String stripLeadingNoise(String text) {
        int i = 0;
        while (i < text.length()) {
            int codePoint = text.codePointAt(i);
            if (codePoint == '#') {
                int space = text.indexOf(' ', i);
                boolean sentenceContinues = space >= 0 && space + 1 < text.length()
                        && Character.isLowerCase(text.codePointAt(space + 1));
                if (sentenceContinues) {
                    // the hashtag is the first word of the sentence, not a rubric before it
                    return text.substring(i + 1);
                }
                i = space < 0 ? text.length() : space + 1;
            } else if (Character.isLetterOrDigit(codePoint) || codePoint == '«' || codePoint == '"') {
                break;
            } else {
                i += Character.charCount(codePoint);
            }
        }
        return text.substring(i);
    }

    /** The leading run of words typed in capitals, or null when the text does not open with a headline. */
    private String capitalHeadline(String text) {
        List<String> headline = new ArrayList<>();
        int letters = 0;

        for (String word : text.split(" ")) {
            int wordLetters = 0;
            boolean allCapitals = true;
            for (int i = 0; i < word.length(); ) {
                int codePoint = word.codePointAt(i);
                if (Character.isLetter(codePoint)) {
                    wordLetters++;
                    allCapitals &= Character.isUpperCase(codePoint);
                }
                i += Character.charCount(codePoint);
            }
            if (wordLetters == 0 || !allCapitals) {
                break;
            }
            headline.add(word);
            letters += wordLetters;
            if (endsSentence(word)) {
                break;
            }
        }
        // "КОФЕЙНЫЕ ИГРЫ В последний месяц…": the capital "В" opens the next sentence
        while (headline.size() > 2 && headline.get(headline.size() - 1).length() <= 2) {
            letters -= headline.remove(headline.size() - 1).length();
        }
        return headline.size() >= 2 && letters >= MIN_HEADLINE_LETTERS ? String.join(" ", headline) : null;
    }

    private boolean endsSentence(String word) {
        char last = word.charAt(word.length() - 1);
        return last == '.' || last == '!' || last == '?' || last == ':' || last == '…';
    }

    private String toSentenceCase(String headline) {
        String lower = headline.toLowerCase(Locale.ROOT);
        return lower.substring(0, 1).toUpperCase(Locale.ROOT) + lower.substring(1);
    }

    private String firstSentence(String text) {
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            int next = i + Character.charCount(codePoint);
            if (i >= MIN_SENTENCE_LENGTH) {
                if (codePoint == '!' || codePoint == '?' || codePoint == '…') {
                    return text.substring(0, next);
                }
                if (codePoint == '.' && endsSentenceAt(text, i)) {
                    return text.substring(0, i);
                }
                if (isPictograph(codePoint)) {
                    return text.substring(0, i);
                }
            }
            i = next;
        }
        return text;
    }

    /** A full stop ends the sentence unless it follows an abbreviation, an initial or a digit ("ул. Баумана", "В. И.", "3.10"). */
    private boolean endsSentenceAt(String text, int dot) {
        if (dot + 1 < text.length() && text.charAt(dot + 1) != ' ') {
            return false;
        }
        int wordStart = dot;
        while (wordStart > 0 && Character.isLetter(text.charAt(wordStart - 1))) {
            wordStart--;
        }
        int wordLength = dot - wordStart;
        if (wordLength < 3) {
            return false;
        }
        if (dot + 2 >= text.length()) {
            return true;
        }
        int following = text.codePointAt(dot + 2);
        return !Character.isLowerCase(following);
    }

    /** Emoji and other pictures, but not signs that belong to names and prices (®, №, ₽). */
    private boolean isPictograph(int codePoint) {
        return codePoint >= 0x1F000
                || (codePoint >= 0x2190 && Character.getType(codePoint) == Character.OTHER_SYMBOL);
    }

    private String stripTrailingPunctuation(String title) {
        int end = title.length();
        while (end > 0 && " :;,.*-–—/|".indexOf(title.charAt(end - 1)) >= 0) {
            end--;
        }
        return title.substring(0, end);
    }

    private String shorten(String title) {
        if (title.length() <= MAX_LENGTH) {
            return title;
        }
        int cut = title.lastIndexOf(' ', MAX_LENGTH - 1);
        if (cut < MAX_LENGTH / 2) {
            cut = MAX_LENGTH - 1;
        }
        return stripTrailingPunctuation(title.substring(0, cut)) + ELLIPSIS;
    }
}
