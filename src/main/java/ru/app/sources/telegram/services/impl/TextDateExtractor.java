package ru.app.sources.telegram.services.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.app.sources.telegram.services.EventDateExtractor;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic extraction of an event date from common Russian relative
 * phrases — "сегодня", "завтра", "послезавтра", and weekday mentions such
 * as "в пятницу" or "в следующую пятницу".
 * <p>
 * Runs after {@link NumberDateExtractor} ({@code @Order}) — an explicit
 * dd.mm date in the text always wins over a guessed phrase.
 * <p>
 * Known limitations, left for the future Claude fallback rather than
 * handled here: ranges ("с пятницы по воскресенье"), vaguer wording
 * ("на выходных", "на этой неделе"), and a "следующ-" that doesn't sit
 * anywhere near the weekday it's meant to modify.
 */
@Component
@Slf4j
@Order(1)
public class TextDateExtractor implements EventDateExtractor {

    private static final String TOMORROW = "завтра";
    private static final String DAY_AFTER_TOMORROW = "послезавтра";
    private static final String TODAY = "сегодня";
    private static final String NEXT_WEEK_MARKER = "следующ";

    // Nominative and accusative forms are the same for masculine/neuter
    // weekday names in Russian ("в четверг"); feminine ones differ
    // ("среда" / "в среду"), hence the character-class alternatives.
    private static final Map<Pattern, DayOfWeek> WEEKDAY_PATTERNS = new LinkedHashMap<>();

    static {
        WEEKDAY_PATTERNS.put(Pattern.compile("понедельник", Pattern.CASE_INSENSITIVE), DayOfWeek.MONDAY);
        WEEKDAY_PATTERNS.put(Pattern.compile("вторник", Pattern.CASE_INSENSITIVE), DayOfWeek.TUESDAY);
        WEEKDAY_PATTERNS.put(Pattern.compile("сред[ауе]", Pattern.CASE_INSENSITIVE), DayOfWeek.WEDNESDAY);
        WEEKDAY_PATTERNS.put(Pattern.compile("четверг", Pattern.CASE_INSENSITIVE), DayOfWeek.THURSDAY);
        WEEKDAY_PATTERNS.put(Pattern.compile("пятниц[ауе]", Pattern.CASE_INSENSITIVE), DayOfWeek.FRIDAY);
        WEEKDAY_PATTERNS.put(Pattern.compile("суббот[ауе]", Pattern.CASE_INSENSITIVE), DayOfWeek.SATURDAY);
        WEEKDAY_PATTERNS.put(Pattern.compile("воскресень[ея]", Pattern.CASE_INSENSITIVE), DayOfWeek.SUNDAY);
    }

    /** A relative phrase is a guess: it is used only when the post names no date outright. */
    @Override
    public boolean readsExplicitDates() {
        return false;
    }

    @Override
    public Optional<LocalDate> extract(String text, Instant postedAt) {
        String normalized = text.toLowerCase(Locale.ROOT);
        LocalDate postedDate = postedAt.atOffset(ZoneOffset.UTC).toLocalDate();

        // Order matters: "послезавтра" contains "завтра" as a substring,
        // so the more specific phrase must be checked first.
        if (normalized.contains(DAY_AFTER_TOMORROW)) {
            return Optional.of(postedDate.plusDays(2));
        }
        if (normalized.contains(TOMORROW)) {
            return Optional.of(postedDate.plusDays(1));
        }
        if (normalized.contains(TODAY)) {
            return Optional.of(postedDate);
        }

        Optional<LocalDate> weekday = findWeekday(normalized, postedDate);
        if (weekday.isPresent()) {
            return weekday;
        }

        if (log.isDebugEnabled()) {
            log.debug("No relative-phrase date found, leaving for future LLM fallback: \"{}\"",
                    text.length() > 80 ? text.substring(0, 80) + "..." : text);
        }
        return Optional.empty();
    }

    private Optional<LocalDate> findWeekday(String normalized, LocalDate postedDate) {
        DayOfWeek earliestMatch = null;
        int earliestIndex = Integer.MAX_VALUE;

        for (Map.Entry<Pattern, DayOfWeek> entry : WEEKDAY_PATTERNS.entrySet()) {
            Matcher matcher = entry.getKey().matcher(normalized);
            if (matcher.find() && matcher.start() < earliestIndex) {
                earliestIndex = matcher.start();
                earliestMatch = entry.getValue();
            }
        }

        if (earliestMatch == null) {
            return Optional.empty();
        }

        // Days until the target weekday, treating "today" as a match
        // (posting about an event "в пятницу" on a Friday almost always
        // means today, the same way "сегодня" would).
        int daysAhead = (earliestMatch.getValue() - postedDate.getDayOfWeek().getValue() + 7) % 7;
        LocalDate date = postedDate.plusDays(daysAhead);

        // "в следующую пятницу" means next week's occurrence, not this
        // week's — a simple whole-text check for "следующ-" rather than
        // tying it syntactically to the weekday match.
        if (normalized.contains(NEXT_WEEK_MARKER)) {
            date = date.plusDays(7);
        }

        return Optional.of(date);
    }
}
