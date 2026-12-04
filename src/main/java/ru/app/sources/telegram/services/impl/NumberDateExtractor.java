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
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.springframework.core.Ordered.HIGHEST_PRECEDENCE;

/**
 * Best-effort, deterministic extraction of an event date (not the post's
 * publish date) from free-text Telegram announcements — most channels in
 * the source list write the date as "dd.mm" or "dd.mm.yyyy" somewhere in
 * the post.
 * <p>
 * This deliberately does NOT try to understand relative wording
 * ("сегодня", "в субботу", "на следующей неделе") or ranges
 * ("12-14.11") — per the architecture doc's parse-first/LLM-fallback
 * principle, those ambiguous cases are left for a future Claude fallback
 * rather than guessed at here.
 * <p>
 * Known limitation: a dd.mm-shaped number that isn't actually a date
 * (e.g. "1.5 литра") can be misread as one. There's no cheap deterministic
 * fix for that without more context words, so for now it's an accepted
 * trade-off rather than something this class tries to solve.
 */
@Component
@Slf4j
@Order(value = HIGHEST_PRECEDENCE)
public class NumberDateExtractor implements EventDateExtractor {

    // dd.mm or dd.mm.yy(yy), word-bounded so it doesn't grab a time (10:23).
    // Day/month validity is checked below, not in the regex, to keep it readable.
    private static final Pattern DATE_PATTERN =
            Pattern.compile("(?<![\\d.])(\\d{1,2})\\.(\\d{1,2})(?:\\.(\\d{2,4}))?(?![\\d.])");

    @Override
    public Optional<LocalDate> extract(String text, Instant postedAt) {
        return findFirst(text, postedAt).map(found -> found.dates().from());
    }

    @Override
    public Optional<FoundDate> findFirst(String text, Instant postedAt) {
        Matcher matcher = DATE_PATTERN.matcher(text);
        LocalDate postedDate = postedAt.atOffset(ZoneOffset.UTC).toLocalDate();

        while (matcher.find()) {
            Optional<LocalDate> parsed = toLocalDate(matcher, postedDate);
            if (parsed.isPresent()) {
                return Optional.of(new FoundDate(matcher.start(), EventDateRange.singleDay(parsed.get())));
            }
        }
        if (log.isDebugEnabled()) {
            log.debug("No confident date found, leaving for future LLM fallback: \"{}\"",
                    text.length() > 80 ? text.substring(0, 80) + "..." : text);
        }
        return Optional.empty();
    }

    private Optional<LocalDate> toLocalDate(Matcher matcher, LocalDate postedDate) {
        int day = Integer.parseInt(matcher.group(1));
        int month = Integer.parseInt(matcher.group(2));
        String yearGroup = matcher.group(3);

        if (day < FIRST_DAY_OF_MONTH || day > LAST_DAY_OF_MONTH || month < JANUARY || month > DECEMBER) {
            return Optional.empty();
        }

        int year = resolveYear(yearGroup, postedDate);

        try {
            LocalDate date = LocalDate.of(year, month, day);
            // No explicit year was written and the date would already be
            // more than ~2 months in the past relative to the post — these
            // are event announcements (posted ahead of time, not after),
            // so assume it rolled over into next year.
            if (yearGroup == null && date.isBefore(postedDate.minusMonths(2))) {
                date = date.plusYears(1);
            }
            return Optional.of(date);
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }

    private int resolveYear(String yearGroup, LocalDate postedDate) {
        if (yearGroup == null) {
            return postedDate.getYear();
        }
        return yearGroup.length() == 2 ? 2000 + Integer.parseInt(yearGroup) : Integer.parseInt(yearGroup);
    }
}
