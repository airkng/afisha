package ru.app.sources.telegram.services.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.app.sources.telegram.dto.EventDateRange;
import ru.app.sources.telegram.dto.FoundDate;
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
 * a single day ("10 июля", "22 ноября 2026") or a run of days
 * ("25-26 сентября", "с 5 по 7 декабря", "5 и 6 декабря").
 * <p>
 * Runs after {@link NumberDateExtractor} and before {@link TextDateExtractor}
 * (see the {@code @Order} values): a named month is just as explicit as a
 * numeric dd.mm date, so it should win over a guessed relative phrase, but
 * {@link NumberDateExtractor} is tried first since it's the cheaper/more
 * common case.
 * <p>
 * When a text names several dates, the one mentioned first wins.
 * <p>
 * Known limitations: a run of days that crosses a month boundary
 * ("30 ноября — 2 декабря") is read as its last day only, and "5 и 12
 * декабря" (two separate days, not a run) keeps just the first.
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

    private static final String MONTH = "(?<month>" + String.join("|", MONTHS.keySet()) + ")";
    private static final String OPTIONAL_YEAR = "(?:\\s+(?<year>\\d{4}))?";
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    // "25-26 сентября" / "25–26 сентября 2026"
    private static final Pattern DASH_RANGE = Pattern.compile(
            "(?<!\\d)(?<day>\\d{1,2})\\s*[-\u2013\u2014]\\s*(?<lastDay>\\d{1,2})\\s+" + MONTH + OPTIONAL_YEAR, FLAGS);

    // "с 5 по 7 декабря"
    private static final Pattern FROM_TO_RANGE = Pattern.compile(
            "(?<![\\p{L}\\d])с\\s+(?<day>\\d{1,2})\\s+по\\s+(?<lastDay>\\d{1,2})\\s+" + MONTH + OPTIONAL_YEAR, FLAGS);

    // "5 и 6 декабря" — a run only when the days are consecutive
    private static final Pattern AND_RANGE = Pattern.compile(
            "(?<!\\d)(?<day>\\d{1,2})\\s+и\\s+(?<lastDay>\\d{1,2})\\s+" + MONTH + OPTIONAL_YEAR, FLAGS);

    // "10 июля" / "22 ноября 2026"
    private static final Pattern SINGLE_DAY = Pattern.compile(
            "(?<!\\d)(?<day>\\d{1,2})\\s+" + MONTH + OPTIONAL_YEAR, FLAGS);

    @Override
    public Optional<LocalDate> extract(String text, Instant postedAt) {
        return extractRange(text, postedAt).map(EventDateRange::from);
    }

    @Override
    public Optional<EventDateRange> extractRange(String text, Instant postedAt) {
        return findFirst(text, postedAt).map(FoundDate::dates);
    }

    @Override
    public Optional<FoundDate> findFirst(String text, Instant postedAt) {
        LocalDate postedDate = postedAt.atOffset(ZoneOffset.UTC).toLocalDate();

        FoundDate earliest = null;
        FoundDate[] found = {
                firstMatch(DASH_RANGE, true, false, text, postedDate),
                firstMatch(FROM_TO_RANGE, true, false, text, postedDate),
                firstMatch(AND_RANGE, true, true, text, postedDate),
                firstMatch(SINGLE_DAY, false, false, text, postedDate)
        };
        // Ranges are listed before the single day on purpose: on a tie the
        // range wins, and "25-26 сентября" starts earlier than the
        // "26 сентября" the single-day pattern would find inside it.
        for (FoundDate candidate : found) {
            if (candidate != null && (earliest == null || candidate.position() < earliest.position())) {
                earliest = candidate;
            }
        }

        if (earliest == null) {
            if (log.isDebugEnabled()) {
                log.debug("No month-name date found, leaving for future LLM fallback: \"{}\"",
                        text.length() > 80 ? text.substring(0, 80) + "..." : text);
            }
            return Optional.empty();
        }
        return Optional.of(earliest);
    }

    private FoundDate firstMatch(Pattern pattern, boolean hasLastDay, boolean onlyConsecutiveDays,
                             String text, LocalDate postedDate) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            Optional<LocalDate> from = toDate(matcher, postedDate);
            if (from.isEmpty()) {
                continue;
            }
            LocalDate to = hasLastDay
                    ? lastDay(from.get(), Integer.parseInt(matcher.group("lastDay")), onlyConsecutiveDays)
                    : null;
            return new FoundDate(matcher.start(), new EventDateRange(from.get(), to));
        }
        return null;
    }

    private Optional<LocalDate> toDate(Matcher matcher, LocalDate postedDate) {
        int day = Integer.parseInt(matcher.group("day"));
        int month = MONTHS.get(matcher.group("month").toLowerCase(Locale.ROOT));
        String yearGroup = matcher.group("year");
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

    /** The last day of the run, or null when the numbers do not make a run (then it is a single day). */
    private LocalDate lastDay(LocalDate from, int lastDayOfMonth, boolean onlyConsecutiveDays) {
        int firstDayOfMonth = from.getDayOfMonth();
        boolean isRun = lastDayOfMonth > firstDayOfMonth
                && lastDayOfMonth <= from.lengthOfMonth()
                && (!onlyConsecutiveDays || lastDayOfMonth == firstDayOfMonth + 1);
        return isRun ? from.withDayOfMonth(lastDayOfMonth) : null;
    }
}
