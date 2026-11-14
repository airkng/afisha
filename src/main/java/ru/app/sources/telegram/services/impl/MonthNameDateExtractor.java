package ru.app.sources.telegram.services.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.app.sources.telegram.services.EventDateExtractor;

import java.time.DateTimeException;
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
 * Deterministic extraction of dates written with a Russian month name —
 * "10 июля", "22 ноября", or a day range such as "25-26 сентября".
 * <p>
 * Runs after {@link NumberDateExtractor} and before {@link TextDateExtractor}
 * (see the {@code @Order} values): a named month is just as explicit as a
 * numeric dd.mm date, so it should win over a guessed relative phrase, but
 * {@link NumberDateExtractor} is tried first since it's the cheaper/more
 * common case.
 * <p>
 * Known limitation: for a day range ("25-26 сентября") only the first day
 * is kept — {@link ru.app.sources.telegram.dto.TelegramPost} models a
 * single date, not a range, so modelling multi-day events properly is left
 * for the persistence layer / a later architecture decision, not this class.
 */
@Component
@Slf4j
@Order(0)
public class MonthNameDateExtractor implements EventDateExtractor {

    private static final Map<String, Integer> MONTHS = new LinkedHashMap<>();

    static {
        MONTHS.put("января", 1);
        MONTHS.put("февраля", 2);
        MONTHS.put("марта", 3);
        MONTHS.put("апреля", 4);
        MONTHS.put("мая", 5);
        MONTHS.put("июня", 6);
        MONTHS.put("июля", 7);
        MONTHS.put("августа", 8);
        MONTHS.put("сентября", 9);
        MONTHS.put("октября", 10);
        MONTHS.put("ноября", 11);
        MONTHS.put("декабря", 12);
    }

    private static final String MONTH_ALTERNATION = String.join("|", MONTHS.keySet());

    // "25-26 сентября" / "25–26 сентября 2026" — only the first day of the range is captured.
    private static final Pattern RANGE_PATTERN = Pattern.compile(
            "(?<!\\d)(\\d{1,2})\\s*[-\u2013\u2014]\\s*\\d{1,2}\\s+(" + MONTH_ALTERNATION + ")(?:\\s+(\\d{4}))?",
            Pattern.CASE_INSENSITIVE);

    // "10 июля" / "22 ноября 2026"
    private static final Pattern SINGLE_PATTERN = Pattern.compile(
            "(?<!\\d)(\\d{1,2})\\s+(" + MONTH_ALTERNATION + ")(?:\\s+(\\d{4}))?",
            Pattern.CASE_INSENSITIVE);

    @Override
    public Optional<LocalDate> extract(String text, Instant postedAt) {
        LocalDate postedDate = postedAt.atOffset(ZoneOffset.UTC).toLocalDate();

        // Range is checked first on purpose, even though SINGLE_PATTERN
        // would also match its second half ("26 сентября") correctly —
        // this makes it explicit that the range form is handled, not an
        // accident of regex overlap.
        Optional<LocalDate> fromRange = match(RANGE_PATTERN, text, postedDate);
        if (fromRange.isPresent()) {
            return fromRange;
        }

        Optional<LocalDate> fromSingle = match(SINGLE_PATTERN, text, postedDate);
        if (fromSingle.isPresent()) {
            return fromSingle;
        }

        if (log.isDebugEnabled()) {
            log.debug("No month-name date found, leaving for future LLM fallback: \"{}\"",
                    text.length() > 80 ? text.substring(0, 80) + "..." : text);
        }
        return Optional.empty();
    }

    private Optional<LocalDate> match(Pattern pattern, String text, LocalDate postedDate) {
        Matcher matcher = pattern.matcher(text);
        if (!matcher.find()) {
            return Optional.empty();
        }

        int day = Integer.parseInt(matcher.group(1));
        int month = MONTHS.get(matcher.group(2).toLowerCase(Locale.ROOT));
        String yearGroup = matcher.group(3);
        int year = yearGroup != null ? Integer.parseInt(yearGroup) : postedDate.getYear();

        try {
            LocalDate date = LocalDate.of(year, month, day);
            // Same rollover rule as NumberDateExtractor: no explicit year
            // and the date is already well in the past relative to the
            // post — assume it rolled over into next year.
            if (yearGroup == null && date.isBefore(postedDate.minusMonths(2))) {
                date = date.plusYears(1);
            }
            return Optional.of(date);
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }
}
