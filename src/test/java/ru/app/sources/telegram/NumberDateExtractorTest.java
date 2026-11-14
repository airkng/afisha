package ru.app.sources.telegram;

import org.junit.jupiter.api.Test;
import ru.app.sources.telegram.services.impl.NumberDateExtractor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class NumberDateExtractorTest {

    private final NumberDateExtractor extractor = new NumberDateExtractor();

    @Test
    void extractsDdMmAndFillsInCurrentYear() {
        Instant postedAt = atUtc(2026, 11, 10);

        var result = extractor.extract("Концерт состоится 15.11, приходите все!", postedAt);

        assertThat(result).contains(LocalDate.of(2026, 11, 15));
    }

    @Test
    void extractsExplicitFourDigitYear() {
        Instant postedAt = atUtc(2026, 11, 10);

        var result = extractor.extract("Фестиваль пройдёт 20.01.2027", postedAt);

        assertThat(result).contains(LocalDate.of(2027, 1, 20));
    }

    @Test
    void rollsOverToNextYearWhenDateIsFarInThePast() {
        // Posted in November, date reads "10.02" with no year — that's
        // clearly next February, not one that already happened in March.
        Instant postedAt = atUtc(2026, 11, 10);

        var result = extractor.extract("Ждём вас 10.02 на открытии", postedAt);

        assertThat(result).contains(LocalDate.of(2027, 2, 10));
    }

    @Test
    void returnsEmptyForRelativeWording() {
        var result = extractor.extract("Встречаемся в субботу вечером", atUtc(2026, 11, 10));

        assertThat(result).isEmpty();
    }

    @Test
    void returnsEmptyWhenNoPlausibleDateShapeIsPresent() {
        var result = extractor.extract("Открыты каждый день с 9 до 21", atUtc(2026, 11, 10));

        assertThat(result).isEmpty();
    }

    private Instant atUtc(int year, int month, int day) {
        return LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant();
    }
}
