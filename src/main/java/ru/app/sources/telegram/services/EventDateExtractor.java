package ru.app.sources.telegram.services;

import ru.app.sources.telegram.dto.EventDateRange;
import ru.app.sources.telegram.dto.FoundDate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

public interface EventDateExtractor {
    int FIRST_DAY_OF_MONTH = 1;
    int LAST_DAY_OF_MONTH = 31;
    int JANUARY = 1;
    int DECEMBER = 12;

    Optional<LocalDate> extract(String text, Instant postedAt);

    /**
     * The same as {@link #extract}, but keeps the last day when the text
     * names a run of days ("25-26 сентября"). An extractor that only ever
     * finds a single day does not need to override it.
     */
    default Optional<EventDateRange> extractRange(String text, Instant postedAt) {
        return extract(text, postedAt).map(EventDateRange::singleDay);
    }

    /**
     * The date mentioned first in the text, with the position it starts
     * at, so that dates read by different extractors can be compared by
     * where they stand ({@link ru.app.sources.telegram.services.impl.EventDateResolver}).
     * An extractor that cannot tell a position reports 0.
     */
    default Optional<FoundDate> findFirst(String text, Instant postedAt) {
        return extractRange(text, postedAt).map(dates -> new FoundDate(0, dates));
    }

    /**
     * Whether the dates this extractor reads are written outright (numbers,
     * a month name). A relative phrase ("в субботу") is a guess: it is used
     * only when no outright date is found.
     */
    default boolean readsExplicitDates() {
        return true;
    }
}
