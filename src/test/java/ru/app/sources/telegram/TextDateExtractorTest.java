package ru.app.sources.telegram;

import org.junit.jupiter.api.Test;
import ru.app.sources.telegram.services.impl.TextDateExtractor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class TextDateExtractorTest {

    private final TextDateExtractor extractor = new TextDateExtractor();

    // 2026-11-10 is a Tuesday.
    private final Instant postedOnTuesday = atUtc(2026, 11, 10);

    @Test
    void resolvesToday() {
        assertThat(extractor.extract("Сегодня концерт в парке!", postedOnTuesday))
                .contains(LocalDate.of(2026, 11, 10));
    }

    @Test
    void resolvesTomorrow() {
        assertThat(extractor.extract("Завтра открытие выставки", postedOnTuesday))
                .contains(LocalDate.of(2026, 11, 11));
    }

    @Test
    void resolvesDayAfterTomorrowAndDoesNotConfuseItWithTomorrow() {
        assertThat(extractor.extract("Послезавтра стендап", postedOnTuesday))
                .contains(LocalDate.of(2026, 11, 12));
    }

    @Test
    void resolvesUpcomingWeekdayMentionedInAccusativeCase() {
        // Posted Tuesday, "в пятницу" -> this week's Friday.
        assertThat(extractor.extract("Ждём вас в пятницу на дегустации", postedOnTuesday))
                .contains(LocalDate.of(2026, 11, 13));
    }

    @Test
    void treatsSameWeekdayAsTodayRatherThanAWeekAhead() {
        // Posted Tuesday, "во вторник" -> today, not next Tuesday.
        assertThat(extractor.extract("Во вторник открытие сезона", postedOnTuesday))
                .contains(LocalDate.of(2026, 11, 10));
    }

    @Test
    void nextWeekMarkerPushesWeekdayAWeekFurtherOut() {
        // Posted Tuesday, "в следующую пятницу" -> Friday of the week after this one.
        assertThat(extractor.extract("В следующую пятницу большой концерт", postedOnTuesday))
                .contains(LocalDate.of(2026, 11, 20));
    }

    @Test
    void returnsEmptyForVagueWording() {
        assertThat(extractor.extract("Заходите на выходных, будет весело", postedOnTuesday))
                .isEmpty();
    }

    private Instant atUtc(int year, int month, int day) {
        return LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant();
    }
}
