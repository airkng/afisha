package ru.app.classification.dto;

import ru.app.classification.service.RawItemClassifierCreator;
import ru.app.persistence.enums.RawItemStatus;

import java.util.List;

/**
 * What {@link RawItemClassifierCreator} decided about one raw item.
 * {@code score} is empty when the source kind alone settled the status
 * and no scoring took place.
 */
public record Classification(RawItemStatus status, Integer score, List<String> signals) {

    public Classification {
        signals = List.copyOf(signals);
    }
}
