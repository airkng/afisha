package ru.app.events.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.app.events.dto.EventDraft;
import ru.app.persistence.EventEntity;
import ru.app.persistence.EventMentionEntity;
import ru.app.persistence.RawItemEntity;
import ru.app.persistence.VenueAliasEntity;
import ru.app.persistence.VenueEntity;
import ru.app.persistence.enums.RawItemStatus;
import ru.app.persistence.repository.EventMentionRepository;
import ru.app.persistence.repository.EventRepository;
import ru.app.persistence.repository.RawItemRepository;
import ru.app.persistence.repository.VenueAliasRepository;
import ru.app.persistence.repository.VenueRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Turns source items into canonical events: every item classified as an
 * event, with a date, and not yet linked to an event either joins an
 * existing event as one more mention or starts a new one.
 * <p>
 * Items are taken oldest first, so the first announcement of an event
 * becomes its primary mention and gives the event its fields; later posts
 * about it (a reminder, a repost in another channel) only add mentions.
 * <p>
 * Known limitations: one item yields one event, so a "мероприятия недели"
 * post becomes a single event on its first date; and an event is not
 * revised when its primary post is edited or later reclassified.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EventAssemblyService {

    private final RawItemRepository rawItemRepository;
    private final EventRepository eventRepository;
    private final EventMentionRepository eventMentionRepository;
    private final VenueRepository venueRepository;
    private final VenueAliasRepository venueAliasRepository;
    private final EventDraftFactory draftFactory;
    private final EventDuplicateRule duplicateRule;

    /** @return how many new events were created */
    @Transactional
    public int assemblePending() {
        VenueMatcher venueMatcher = new VenueMatcher(aliasesByVenueId());
        List<RawItemEntity> items = rawItemRepository.findWithStatusAndDateButNoEvent(RawItemStatus.EVENT);

        int created = 0;
        for (RawItemEntity item : items) {
            VenueEntity sourceVenue = item.getSource().getDefaultVenue();
            EventDraft draft = draftFactory.create(
                    item.getTitle(), item.getText(), item.getEventDate(), item.getEventDateTo(),
                    sourceVenue != null ? sourceVenue.getId() : null, venueMatcher);

            Optional<EventEntity> sameEvent = findSameEvent(draft);
            EventEntity event = sameEvent.orElseGet(() -> eventRepository.save(toEntity(draft)));
            if (sameEvent.isEmpty()) {
                created++;
            }

            EventMentionEntity mention = new EventMentionEntity();
            mention.setEvent(event);
            mention.setRawItem(item);
            mention.setPrimary(sameEvent.isEmpty());
            eventMentionRepository.save(mention);
        }

        log.info("Assembled events from {} items: {} new events, {} added to existing ones",
                items.size(), created, items.size() - created);
        return created;
    }

    private Optional<EventEntity> findSameEvent(EventDraft draft) {
        for (EventEntity candidate : eventRepository.findOverlapping(draft.dateFrom(), draft.lastDay())) {
            if (duplicateRule.isSameEvent(toDraft(candidate), draft)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    private EventDraft toDraft(EventEntity event) {
        return new EventDraft(
                event.getTitle(), event.getDateFrom(), event.getDateTo(), event.getStartTime(),
                event.getVenue() != null ? event.getVenue().getId() : null);
    }

    private EventEntity toEntity(EventDraft draft) {
        EventEntity event = new EventEntity();
        event.setTitle(draft.title());
        event.setDateFrom(draft.dateFrom());
        event.setDateTo(draft.dateTo());
        event.setStartTime(draft.startTime());
        if (draft.venueId() != null) {
            event.setVenue(venueRepository.getReferenceById(draft.venueId()));
        }
        return event;
    }

    private Map<Long, List<String>> aliasesByVenueId() {
        Map<Long, List<String>> aliases = new HashMap<>();
        for (VenueAliasEntity alias : venueAliasRepository.findAll()) {
            aliases.computeIfAbsent(alias.getVenue().getId(), id -> new ArrayList<>()).add(alias.getAlias());
        }
        return aliases;
    }
}
