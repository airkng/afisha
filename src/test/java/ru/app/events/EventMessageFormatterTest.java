package ru.app.events;

import org.junit.jupiter.api.Test;
import ru.app.events.service.EventMessageFormatter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EventMessageFormatterTest {

    private static final String CALENDAR = "🗓";

    private final EventMessageFormatter formatter = new EventMessageFormatter();

    @Test
    void oneDayEventWithEverythingKnown() {
        String message = formatter.format(LocalDate.of(2026, 11, 15), null, LocalTime.of(19, 0), "Бар Top hop",
                "Раскладываем доски", "https://t.me/beer_chess/1", List.of());

        assertThat(message).isEqualTo(CALENDAR + " 15 ноября, 19:00 · Бар Top hop\n\nРаскладываем доски\n\nhttps://t.me/beer_chess/1");
    }

    @Test
    void timeAndVenueAreLeftOutWhenUnknown() {
        String message = formatter.format(LocalDate.of(2026, 6, 28), null, null, null,
                "Beer Mile Kazan", "https://t.me/mrckazan/1", List.of());

        assertThat(message).isEqualTo(CALENDAR + " 28 июня\n\nBeer Mile Kazan\n\nhttps://t.me/mrckazan/1");
    }

    @Test
    void runOfDaysWithinAMonthAndAcrossMonths() {
        assertThat(formatter.format(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 6), null, null, "т", "u", List.of()))
                .isEqualTo(CALENDAR + " 5–6 декабря\n\nт\n\nu");
        assertThat(formatter.format(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 2), null, null, "т", "u", List.of()))
                .isEqualTo(CALENDAR + " 30 ноября – 2 декабря\n\nт\n\nu");
    }

    @Test
    void otherPostsAboutTheEventAreListedAsLinks() {
        String message = formatter.format(LocalDate.of(2026, 8, 29), null, LocalTime.of(14, 0), "Национальная библиотека РТ",
                "Дания Жанси станет гостем клуба", "https://t.me/lok_club/1", List.of("https://t.me/lok_club/2", "https://t.me/millikitaphane/3"));

        assertThat(message).isEqualTo(CALENDAR + " 29 августа, 14:00 · Национальная библиотека РТ\n\nДания Жанси станет гостем клуба\n\n"
                + "https://t.me/lok_club/1\nЕщё пишут: https://t.me/lok_club/2, https://t.me/millikitaphane/3");
    }

    @Test
    void veryLongTextIsCutToFitATelegramMessage() {
        String message = formatter.format(LocalDate.of(2026, 11, 15), null, null, null, "я".repeat(5000), "u", List.of());

        assertThat(message.length()).isEqualTo((CALENDAR + " 15 ноября\n\n").length() + 3500 + "…\n\nu".length());
    }
}
