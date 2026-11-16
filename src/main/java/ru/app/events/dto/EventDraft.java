package ru.app.events.dto;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * What can be said about an event from one source item, before it is
 * stored: the fields a canonical event is made of, and the ones two items
 * are compared by to tell whether they describe the same event.
 * {@code dateTo}, {@code startTime} and {@code venueId} may be empty.
 */
public record EventDraft(String title, LocalDate dateFrom, LocalDate dateTo, LocalTime startTime, Long venueId) {

    /** The last day of the event: {@code dateTo}, or {@code dateFrom} for a one-day event. */
    public LocalDate lastDay() {
        return dateTo != null ? dateTo : dateFrom;
    }
}
