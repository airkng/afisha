package ru.app.classification.service;

import lombok.RequiredArgsConstructor;
import ru.app.classification.dto.Classification;
import ru.app.classification.dto.EventScore;
import ru.app.persistence.enums.RawItemStatus;
import ru.app.persistence.enums.SourceKind;

import java.util.List;

/**
 * Sets a raw item's status by rules. The source kind is looked at first
 * (architecture doc, "Отбор событий, склейка и места"):
 * <ul>
 *   <li>AFISHA — every item is an event, nothing to score;</li>
 *   <li>EDITORIAL — articles about places, never events;</li>
 *   <li>MIXED_FEED — the text is scored by {@link EventScorer}.</li>
 * </ul>
 */
@RequiredArgsConstructor
public class RawItemClassifierCreator {

    public static final String AFISHA_SOURCE_SIGNAL = "afisha-source";
    public static final String EDITORIAL_SOURCE_SIGNAL = "editorial-source";

    private final EventScorer eventScorer;

    public Classification classify(SourceKind sourceKind, String text, boolean hasEventDate) {
        return switch (sourceKind) {
            case AFISHA -> new Classification(RawItemStatus.EVENT, null, List.of(AFISHA_SOURCE_SIGNAL));
            case EDITORIAL -> new Classification(RawItemStatus.NOT_EVENT, null, List.of(EDITORIAL_SOURCE_SIGNAL));
            case MIXED_FEED -> {
                EventScore score = eventScorer.score(text, hasEventDate);
                yield new Classification(score.status(), score.score(), score.signals());
            }
        };
    }
}
