package ru.app.sources.telegram;

import org.junit.jupiter.api.Test;
import ru.app.sources.telegram.services.impl.MonthNameDateExtractor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class MonthNameDateExtractorTest {

    private final MonthNameDateExtractor extractor = new MonthNameDateExtractor();

    @Test
    void extractsSingleDateWithinSameYear() {
        var result = extractor.extract("Концерт пройдёт 10 июля на главной сцене", atUtc(2026, 5, 1));

        assertThat(result).contains(LocalDate.of(2026, 7, 10));
    }

    @Test
    void extractsExplicitYear() {
        var result = extractor.extract("Ярмарка 22 ноября 2026 на площади", atUtc(2026, 9, 1));

        assertThat(result).contains(LocalDate.of(2026, 11, 22));
    }

    @Test
    void extractsFirstDayOfARange() {
        var result = extractor.extract("Фестиваль пройдёт 25-26 сентября в парке", atUtc(2026, 8, 1));

        assertThat(result).contains(LocalDate.of(2026, 9, 25));
    }

    @Test
    void extractsFirstDayOfARangeWithEnDash() {
        var result = extractor.extract("Выставка 3–05 декабря", atUtc(2026, 11, 1));

        assertThat(result).contains(LocalDate.of(2026, 12, 3));
    }

    @Test
    void rollsOverToNextYearWhenNoYearGivenAndDateIsFarInThePast() {
        // Posted in November, "5 января" with no year clearly means next January.
        var result = extractor.extract("Открытие 5 января", atUtc(2026, 11, 10));

        assertThat(result).contains(LocalDate.of(2027, 1, 5));
    }

    @Test
    void returnsEmptyWhenNoMonthNameIsPresent()  {
        var result = extractor.extract("Встречаемся в субботу вечером", atUtc(2026, 11, 10));

        assertThat(result).isEmpty();
    }

    private Instant atUtc(int year, int month, int day) {
        return LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant();
    }
}
