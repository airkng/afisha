package ru.app.classification.dto;

import ru.app.classification.service.EventScorer;

import java.util.List;

/**
 * The rules {@link EventScorer} works by, loaded from {@code event-scoring.yaml}.
 * <p>
 * A score of {@code eventThreshold} or more means EVENT, a score of
 * {@code notEventThreshold} or less means NOT_EVENT, anything between is
 * the grey zone (UNKNOWN).
 */
public record EventScoringRules(
        int eventDateWeight,
        int eventThreshold,
        int notEventThreshold,
        List<EventSignalGroup> groups
) {
    public EventScoringRules {
        if (notEventThreshold >= eventThreshold) {
            throw new IllegalArgumentException(
                    "not-event-threshold (%d) must be lower than event-threshold (%d)"
                            .formatted(notEventThreshold, eventThreshold));
        }
        groups = List.copyOf(groups);
    }
}
