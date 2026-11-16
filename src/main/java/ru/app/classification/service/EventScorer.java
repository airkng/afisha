package ru.app.classification.service;

import ru.app.classification.dto.EventSignalGroup;
import ru.app.classification.util.TextNormalizer;
import ru.app.classification.dto.EventScore;
import ru.app.classification.dto.EventScoringRules;
import ru.app.persistence.enums.RawItemStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * Decides by rules whether a post of a mixed feed is an event announcement.
 * <p>
 * The score is a sum of weights: one for a recognised event date, one for
 * each signal group whose words occur in the text. Groups with negative
 * weights pull the score down (a report about a past event, a vacancy).
 * It is a score, not a probability: the weights and thresholds in
 * {@code event-scoring.yaml} were picked against a hand-labelled sample of
 * real posts and should be re-checked against one when they change.
 */
public class EventScorer {

    public static final String EVENT_DATE_SIGNAL = "event-date";

    private final EventScoringRules rules;

    public EventScorer(EventScoringRules rules) {
        this.rules = rules;
    }

    /**
     * @param text         the post as published; may be empty (a photo with no caption)
     * @param hasEventDate whether the date extractors found an event date in it
     */
    public EventScore score(String text, boolean hasEventDate) {
        String normalized = TextNormalizer.normalize(text == null ? "" : text);
        List<String> signals = new ArrayList<>();
        int score = 0;

        if (hasEventDate) {
            score += rules.eventDateWeight();
            signals.add(EVENT_DATE_SIGNAL);
        }
        for (EventSignalGroup group : rules.groups()) {
            if (group.matches(normalized)) {
                score += group.weight();
                signals.add(group.name());
            }
        }

        return new EventScore(score, signals, toStatus(score));
    }

    private RawItemStatus toStatus(int score) {
        if (score >= rules.eventThreshold()) {
            return RawItemStatus.EVENT;
        }
        if (score <= rules.notEventThreshold()) {
            return RawItemStatus.NOT_EVENT;
        }
        return RawItemStatus.UNKNOWN;
    }
}
