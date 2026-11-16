package ru.app.events.service;

import org.springframework.stereotype.Component;
import ru.app.events.dto.EventDraft;

import java.time.LocalDate;

/**
 * Builds an {@link EventDraft} from one source item: title and start time
 * from the text, venue from the text or from the source's default.
 * <p>
 * Venue: a source tied to one venue (a library's own channel) keeps that
 * venue whenever the text names it, even if another venue — a partner or
 * an organiser — is named first. Otherwise the first venue the text
 * mentions is taken, and the source's default venue is the fallback.
 */
@Component
public class EventDraftFactory {

    private final EventTitleExtractor titleExtractor;
    private final EventTimeExtractor timeExtractor;

    public EventDraftFactory(EventTitleExtractor titleExtractor, EventTimeExtractor timeExtractor) {
        this.titleExtractor = titleExtractor;
        this.timeExtractor = timeExtractor;
    }

    /**
     * @param dateTo               empty for a one-day event
     * @param sourceDefaultVenueId empty when the source is not tied to one venue
     */
    public EventDraft create(String text, LocalDate dateFrom, LocalDate dateTo,
                             Long sourceDefaultVenueId, VenueMatcher venueMatcher) {
        return new EventDraft(
                titleExtractor.extract(text),
                dateFrom,
                dateTo,
                timeExtractor.extract(text).orElse(null),
                resolveVenue(text, sourceDefaultVenueId, venueMatcher));
    }

    private Long resolveVenue(String text, Long sourceDefaultVenueId, VenueMatcher venueMatcher) {
        if (sourceDefaultVenueId != null && venueMatcher.mentions(text, sourceDefaultVenueId)) {
            return sourceDefaultVenueId;
        }
        return venueMatcher.find(text).orElse(sourceDefaultVenueId);
    }
}
