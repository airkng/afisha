package ru.app.events;

import org.junit.jupiter.api.Test;
import ru.app.events.service.EventTimeExtractor;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class EventTimeExtractorTest {

    private final EventTimeExtractor extractor = new EventTimeExtractor();

    @Test
    void readsTimeWithColonDotOrInWords() {
        assertThat(extractor.extract("сбор гостей 19:00")).contains(LocalTime.of(19, 0));
        assertThat(extractor.extract("Среда // 11 ноября // 18.30")).contains(LocalTime.of(18, 30));
        assertThat(extractor.extract("ждём вас в 19 часов")).contains(LocalTime.of(19, 0));
    }

    @Test
    void dayAndMonthWithADotIsNotATime() {
        assertThat(extractor.extract("увидимся 15.11")).isEmpty();
        assertThat(extractor.extract("📘 3.10 14:00 РЕГИСТРАЦИЯ")).contains(LocalTime.of(14, 0));
    }

    @Test
    void timeIntroducedAsTheStartWinsOverAnEarlierOne() {
        assertThat(extractor.extract("Коктейли 2 по цене 1 с 20:00. Начало в 22:00")).contains(LocalTime.of(22, 0));
        assertThat(extractor.extract("Пробежим в темпе 6:30/км. 📅 04.04.2026 ⏰ 12:50 📍 ул. Профсоюзная, 12"))
                .contains(LocalTime.of(12, 50));
        assertThat(extractor.extract("Место: бар Фомин Время старта: 13:00")).contains(LocalTime.of(13, 0));
    }

    @Test
    void runningPaceIsNotATime() {
        assertThat(extractor.extract("бежим в комфортном темпе 6:30/км")).isEmpty();
    }

    @Test
    void endOfASpanIsNotAStart() {
        assertThat(extractor.extract("коктейли 2 по цене 1 до 00:00, после 03:30 вход бесплатный")).isEmpty();
        assertThat(extractor.extract("ярмарка работает с 6:00 до 13:00")).contains(LocalTime.of(6, 0));
    }

    @Test
    void textWithoutATimeGivesNothing() {
        assertThat(extractor.extract("Открыты каждый день")).isEmpty();
    }
}
