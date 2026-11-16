package ru.app.classification.dto;

import ru.app.persistence.enums.RawItemStatus;

import java.util.List;

/**
 * The outcome of scoring one post: the total, the names of the signals
 * that produced it (so the decision can be explained), and the status the
 * thresholds turn it into.
 */
public record EventScore(int score, List<String> signals, RawItemStatus status) {

    public EventScore {
        signals = List.copyOf(signals);
    }
}
