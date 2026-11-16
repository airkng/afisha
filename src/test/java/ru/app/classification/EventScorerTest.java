package ru.app.classification;

import org.junit.jupiter.api.Test;
import ru.app.classification.dto.EventScore;
import ru.app.classification.dto.EventScoringRules;
import ru.app.classification.service.EventScorer;
import ru.app.classification.util.EventScoringRulesLoader;
import ru.app.persistence.enums.RawItemStatus;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventScorerTest {

    private final EventScorer scorer = new EventScorer(ScoringTestSupport.productionRules());

    @Test
    void datedAnnouncementWithTimeIsAnEvent() {
        EventScore score = scorer.score(
                "ШАХМАТНЫЙ КЛУБ Пятница // 13 ноября // 19.00 Играем блиц. Необходима предварительная запись", true);

        assertThat(score.status()).isEqualTo(RawItemStatus.EVENT);
        assertThat(score.signals()).containsExactly("event-date", "time", "announcement", "format");
        assertThat(score.score()).isEqualTo(8);
    }

    @Test
    void dateAloneIsNotEnoughAndStaysInTheGreyZone() {
        EventScore score = scorer.score("Кажется, зима уже совсем близко. 13 ноября ожидается снег", true);

        assertThat(score.status()).isEqualTo(RawItemStatus.UNKNOWN);
    }

    @Test
    void textWithNoSignalsIsNotAnEvent() {
        assertThat(scorer.score("Марат, ты лучший бармен!", false).status()).isEqualTo(RawItemStatus.NOT_EVENT);
        assertThat(scorer.score("", false).status()).isEqualTo(RawItemStatus.NOT_EVENT);
        assertThat(scorer.score(null, false).status()).isEqualTo(RawItemStatus.NOT_EVENT);
    }

    @Test
    void reportAboutPastEventIsPulledDownDespiteItsDate() {
        EventScore score = scorer.score("Спасибо, что провели этот фестиваль с нами! 2.11 была лекция", true);

        assertThat(score.signals()).contains("past-report");
        assertThat(score.status()).isEqualTo(RawItemStatus.UNKNOWN);
    }

    @Test
    void eventWithoutRecognisedDateCanStillBeAnEvent() {
        EventScore score = scorer.score("Двери в 22:00, line up: A, B. Вечеринка!", false);

        assertThat(score.status()).isEqualTo(RawItemStatus.EVENT);
    }

    @Test
    void groupAddsItsWeightOnceHoweverManyOfItsWordsOccur() {
        assertThat(scorer.score("Лекция, концерт, выставка и фестиваль", false).score()).isEqualTo(1);
    }

    @Test
    void stemMatchesInflectedFormsButOnlyAtWordStart() {
        assertThat(scorer.score("ждём на лекцию", false).signals()).containsExactly("format");
        assertThat(scorer.score("абилеты и неконцерт", false).signals()).isEmpty();
    }

    @Test
    void yoAndNonBreakingSpacesDoNotBreakMatching() {
        assertThat(scorer.score("Пройдёт вечер", false).signals()).containsExactly("announcement");
        assertThat(scorer.score("вход свободный", false).signals()).containsExactly("announcement");
    }

    @Test
    void timeIsRecognisedWithColonOrDotButDayAndMonthIsNotATime() {
        assertThat(scorer.score("сбор гостей 19:00", false).signals()).containsExactly("time");
        assertThat(scorer.score("Среда // 19.00", false).signals()).containsExactly("time");
        assertThat(scorer.score("увидимся 15.11", false).signals()).isEmpty();
    }

    @Test
    void rulesWithOverlappingThresholdsAreRejected() {
        assertThatThrownBy(() -> new EventScoringRules(3, 2, 2, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void malformedRulesFileIsRejectedWithTheOffendingKey() {
        ByteArrayInputStream yaml = new ByteArrayInputStream("event-date-weight: x\n".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> EventScoringRulesLoader.load(yaml))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("event-date-weight");
    }
}
