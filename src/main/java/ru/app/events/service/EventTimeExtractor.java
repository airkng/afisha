package ru.app.events.service;

import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the time of day an announcement starts at: "19:00", "19.00",
 * "в 19 часов".
 * <p>
 * A time introduced as the start ("Начало в 21:00", "⏰ 12:50", "Время:
 * 13:00") wins over any other; without one, the first time in the text is
 * taken. Times that are clearly not a start are skipped: the end of a
 * span ("до 00:00", "после 03:30") and a running pace ("6:30/км").
 * <p>
 * With a dot, a number pair counts as a time only when the part after the
 * dot cannot be a month: "18.30" is a time, "15.11" is the 15th of
 * November. This loses the rare "19.10" written with a dot.
 */
@Component
public class EventTimeExtractor {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private static final String NOT_AN_END = "(?<!до )(?<!после )";
    private static final String NOT_A_PACE = "(?!\\s*/\\s*км)";
    private static final String HOUR = "(?<hour>[01]?\\d|2[0-3])";

    private static final String CLOCK =
            "(?<![\\d:.])" + NOT_AN_END + HOUR + "(?::(?<minute>[0-5]\\d)(?![\\d:])|\\.(?<dotMinute>00|1[3-9]|[2-5]\\d)(?![\\d.]))" + NOT_A_PACE;

    private static final Pattern ANY_TIME = Pattern.compile(CLOCK);

    private static final Pattern HOURS_IN_WORDS = Pattern.compile("(?<!\\d)" + NOT_AN_END + HOUR + "\\s+час", FLAGS);

    // "Начало в 21:00", "Время старта: 13:00", "⏰ 12:50" — up to a few non-digit characters between the word and the time
    private static final Pattern MARKED_START = Pattern.compile(
            "(?:⏰|время|начало|начинаем|начнем|старт|сбор|двери|вылет)[^\\d]{0,20}?" + CLOCK, FLAGS);

    public Optional<LocalTime> extract(String text) {
        String normalized = text.replace('ё', 'е').replace('Ё', 'Е');

        Matcher marked = MARKED_START.matcher(normalized);
        if (marked.find()) {
            return Optional.of(toTime(marked));
        }

        Matcher clock = ANY_TIME.matcher(normalized);
        Matcher words = HOURS_IN_WORDS.matcher(normalized);
        boolean hasClock = clock.find();
        boolean hasWords = words.find();
        if (hasClock && (!hasWords || clock.start() < words.start())) {
            return Optional.of(toTime(clock));
        }
        if (hasWords) {
            return Optional.of(LocalTime.of(Integer.parseInt(words.group("hour")), 0));
        }
        return Optional.empty();
    }

    private LocalTime toTime(Matcher matcher) {
        String minute = matcher.group("minute") != null ? matcher.group("minute") : matcher.group("dotMinute");
        return LocalTime.of(Integer.parseInt(matcher.group("hour")), Integer.parseInt(minute));
    }
}
