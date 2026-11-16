package ru.app.sources.telegram.dto;

import java.time.LocalDate;

/**
 * The day or run of days an event takes place on. {@code to} is empty for
 * a one-day event and is never earlier than or equal to {@code from}.
 */
public record EventDateRange(LocalDate from, LocalDate to) {

    public EventDateRange {
        if (from == null) {
            throw new IllegalArgumentException("from is required");
        }
        if (to != null && !to.isAfter(from)) {
            throw new IllegalArgumentException("to (%s) must be after from (%s)".formatted(to, from));
        }
    }

    public static EventDateRange singleDay(LocalDate day) {
        return new EventDateRange(day, null);
    }
}
