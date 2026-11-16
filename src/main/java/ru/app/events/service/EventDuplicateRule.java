package ru.app.events.service;

import org.springframework.stereotype.Component;
import ru.app.events.dto.EventDraft;

/**
 * Decides whether two source items describe the same real-world event
 * (architecture doc, "Отбор событий, склейка и места").
 * <p>
 * The rule is conservative on purpose: showing an event twice is a small
 * nuisance, while merging two different events hides one of them.
 * <ol>
 *   <li>The dates must overlap.</li>
 *   <li>Two known but different venues, or two known but different start
 *       times, mean different events.</li>
 *   <li>Otherwise the titles decide. At the same venue a modest likeness
 *       is enough ({@value #SAME_VENUE_SIMILARITY}): an announcement and
 *       its reminder are worded differently but share names. When a venue
 *       is unknown the titles must nearly coincide
 *       ({@value #UNKNOWN_VENUE_SIMILARITY}).</li>
 * </ol>
 * The same venue and time alone are not enough: a library runs a lecture
 * and a book club in different halls at the same hour.
 */
@Component
public class EventDuplicateRule {

    static final double SAME_VENUE_SIMILARITY = 0.25;
    static final double UNKNOWN_VENUE_SIMILARITY = 0.6;

    private final TitleSimilarity titleSimilarity;

    public EventDuplicateRule(TitleSimilarity titleSimilarity) {
        this.titleSimilarity = titleSimilarity;
    }

    public boolean isSameEvent(EventDraft first, EventDraft second) {
        boolean datesOverlap = !first.dateFrom().isAfter(second.lastDay())
                && !second.dateFrom().isAfter(first.lastDay());
        if (!datesOverlap) {
            return false;
        }

        boolean bothVenuesKnown = first.venueId() != null && second.venueId() != null;
        if (bothVenuesKnown && !first.venueId().equals(second.venueId())) {
            return false;
        }

        boolean bothTimesKnown = first.startTime() != null && second.startTime() != null;
        if (bothTimesKnown && !first.startTime().equals(second.startTime())) {
            return false;
        }

        double required = bothVenuesKnown ? SAME_VENUE_SIMILARITY : UNKNOWN_VENUE_SIMILARITY;
        return titleSimilarity.between(first.title(), second.title()) >= required;
    }
}
