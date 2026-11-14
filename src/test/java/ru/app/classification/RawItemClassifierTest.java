package ru.app.classification;

import org.junit.jupiter.api.Test;
import ru.app.persistence.enums.RawItemStatus;
import ru.app.persistence.enums.SourceKind;

import static org.assertj.core.api.Assertions.assertThat;

class RawItemClassifierTest {

    private static final String ANNOUNCEMENT = "Концерт 15.11 в 19:00, билеты на входе";

    private final RawItemClassifier classifier =
            new RawItemClassifier(new EventScorer(ScoringTestSupport.productionRules()));

    @Test
    void afishaItemIsAnEventWithoutScoring() {
        Classification result = classifier.classify(SourceKind.AFISHA, "любой текст", false);

        assertThat(result.status()).isEqualTo(RawItemStatus.EVENT);
        assertThat(result.score()).isNull();
        assertThat(result.signals()).containsExactly(RawItemClassifier.AFISHA_SOURCE_SIGNAL);
    }

    @Test
    void editorialItemIsNeverAnEventEvenWhenItReadsLikeOne() {
        Classification result = classifier.classify(SourceKind.EDITORIAL, ANNOUNCEMENT, true);

        assertThat(result.status()).isEqualTo(RawItemStatus.NOT_EVENT);
        assertThat(result.score()).isNull();
        assertThat(result.signals()).containsExactly(RawItemClassifier.EDITORIAL_SOURCE_SIGNAL);
    }

    @Test
    void mixedFeedItemIsScoredByItsText() {
        Classification result = classifier.classify(SourceKind.MIXED_FEED, ANNOUNCEMENT, true);

        assertThat(result.status()).isEqualTo(RawItemStatus.EVENT);
        assertThat(result.score()).isEqualTo(8);
        assertThat(result.signals()).containsExactly("event-date", "time", "announcement", "format");
    }
}
