package ru.app.events.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.app.events.dto.EventNotification;
import ru.app.persistence.EventEntity;
import ru.app.persistence.EventMentionEntity;
import ru.app.persistence.RawItemEntity;
import ru.app.persistence.repository.EventMentionRepository;
import ru.app.persistence.repository.EventRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Tracks which events have been announced. An event is announced once:
 * when it is sent, {@code notifiedAt} is set, and later mentions of the
 * same event do not trigger another message.
 */
@Service
@RequiredArgsConstructor
public class EventNotificationService {

    private final EventRepository eventRepository;
    private final EventMentionRepository eventMentionRepository;
    private final EventMessageFormatter messageFormatter;

    /**
     * Messages for the events not announced yet that take place between
     * today and {@code lastDay}, soonest first. Events further ahead stay
     * pending until they come within reach.
     */
    @Transactional(readOnly = true)
    public List<EventNotification> pending(LocalDate today, LocalDate lastDay) {
        List<EventNotification> notifications = new ArrayList<>();
        for (EventEntity event : eventRepository.findPendingNotification(today, lastDay)) {
            List<EventMentionEntity> mentions = new ArrayList<>(eventMentionRepository.findByEventIdWithRawItem(event.getId()));
            if (mentions.isEmpty()) {
                continue;
            }
            // the primary mention first: it is the post the event's fields were taken from
            mentions.sort(Comparator.comparing(EventMentionEntity::isPrimary).reversed()
                    .thenComparing(EventMentionEntity::getId));

            RawItemEntity primary = mentions.get(0).getRawItem();
            List<String> otherLinks = mentions.stream().skip(1).map(mention -> mention.getRawItem().getUrl()).toList();

            notifications.add(new EventNotification(event.getId(), messageFormatter.format(
                    event.getDateFrom(), event.getDateTo(), event.getStartTime(),
                    event.getVenue() != null ? event.getVenue().getName() : null,
                    primary.getText(), primary.getUrl(), otherLinks)));
        }
        return notifications;
    }

    @Transactional
    public void markNotified(Long eventId) {
        eventRepository.findById(eventId).ifPresent(event -> event.setNotifiedAt(Instant.now()));
    }
}
