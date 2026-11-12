package ru.app.sources.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
public class EventDateExtractor {

    private static final Logger log = LoggerFactory.getLogger(EventDateExtractor.class);

    // dd.mm or dd.mm.yy(yy), word-bounded so it doesn't grab a time (10:23).
    // Day/month validity is checked below, not in the regex, to keep it readable.
    private static final Pattern DATE_PATTERN =
            Pattern.compile("(?<![\\d.])(\\d{1,2})\\.(\\d{1,2})(?:\\.(\\d{2,4}))?(?![\\d.])");

    public Optional<LocalDate> extract(String text, Instant postedAt) {
        Matcher matcher = DATE_PATTERN.matcher(text);
        LocalDate postedDate = postedAt.atOffset(ZoneOffset.UTC).toLocalDate();

        while (matcher.find()) {
            Optional<LocalDate> parsed = toLocalDate(matcher, postedDate);
            if (parsed.isPresent()) {
                return parsed;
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

        if (day < 1 || day > 31 || month < 1 || month > 12) {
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
