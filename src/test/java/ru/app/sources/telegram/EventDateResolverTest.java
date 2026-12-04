package ru.app.sources.telegram;

import org.junit.jupiter.api.Test;
import ru.app.sources.telegram.dto.EventDateRange;
import ru.app.sources.telegram.services.impl.EventDateResolver;
import ru.app.sources.telegram.services.impl.MonthNameDateExtractor;
import ru.app.sources.telegram.services.impl.NumberDateExtractor;
import ru.app.sources.telegram.services.impl.TextDateExtractor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EventDateResolverTest {

    // 2026-11-10 is a Tuesday.
    private static final Instant POSTED = LocalDate.of(2026, 11, 10).atStartOfDay(ZoneOffset.UTC).toInstant();

    private final EventDateResolver resolver = new EventDateResolver(
            List.of(new NumberDateExtractor(), new MonthNameDateExtractor(), new TextDateExtractor()));

    @Test
    void dateWrittenInWordsWinsOverANumericDateMentionedLater() {
        String text = "Зимний книжный фестиваль состоится 5 и 6 декабря в Национальной библиотеке. "
                + "Дарим подарки! Дата розыгрыша: 15:00, 27.11.2026";

        assertThat(resolver.resolve(text, POSTED))
                .contains(new EventDateRange(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 6)));
    }

    @Test
    void numericDateWinsOverADateInWordsMentionedLater() {
        assertThat(resolver.resolve("Встреча 15.11 в 19:00, следующая — 22 ноября", POSTED))
                .contains(EventDateRange.singleDay(LocalDate.of(2026, 11, 15)));
    }

    @Test
    void relativePhraseIsUsedOnlyWhenNoDateIsWrittenOutright() {
        assertThat(resolver.resolve("В субботу концерт, а 20.11 — лекция", POSTED))
                .contains(EventDateRange.singleDay(LocalDate.of(2026, 11, 20)));
        assertThat(resolver.resolve("В субботу концерт в баре", POSTED))
                .contains(EventDateRange.singleDay(LocalDate.of(2026, 11, 14)));
    }

    @Test
    void textWithoutDatesGivesNothing() {
        assertThat(resolver.resolve("Открыты каждый день", POSTED)).isEmpty();
    }
}
