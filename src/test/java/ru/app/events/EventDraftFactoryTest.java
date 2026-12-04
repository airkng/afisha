package ru.app.events;

import org.junit.jupiter.api.Test;
import ru.app.events.dto.EventDraft;
import ru.app.events.service.EventDraftFactory;
import ru.app.events.service.EventTimeExtractor;
import ru.app.events.service.EventTitleExtractor;
import ru.app.events.service.VenueMatcher;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EventDraftFactoryTest {

    private static final long LIBRARY = 1L;
    private static final long SMENA = 2L;
    private static final LocalDate DEC_5 = LocalDate.of(2026, 12, 5);
    private static final LocalDate DEC_6 = LocalDate.of(2026, 12, 6);

    private final VenueMatcher venues = new VenueMatcher(Map.of(
            LIBRARY, List.of("национальн библиотек"),
            SMENA, List.of("современной культуры смена")));

    private final EventDraftFactory factory = new EventDraftFactory(new EventTitleExtractor(), new EventTimeExtractor());

    @Test
    void buildsTitleDatesTimeAndVenueFromThePost() {
        EventDraft draft = factory.create(
                "#Лекторий Как перевести слова, которых нет? Лекция в Национальной библиотеке. 19.11 19:00",
                LocalDate.of(2026, 11, 19), null, null, venues);

        assertThat(draft).isEqualTo(new EventDraft(
                "Как перевести слова, которых нет?", LocalDate.of(2026, 11, 19), null, LocalTime.of(19, 0), LIBRARY));
    }

    @Test
    void ownTitleOfTheItemIsKeptInsteadOfOneTakenFromTheText() {
        EventDraft draft = factory.create("Ревизор", "Ревизор. Н.В.Гоголь, комедия в двух действиях. Основная сцена, 12+",
                DEC_5, null, LIBRARY, venues);

        assertThat(draft.title()).isEqualTo("Ревизор");
        assertThat(draft.startTime()).isNull();
        assertThat(draft.venueId()).isEqualTo(LIBRARY);
    }

    @Test
    void sourceVenueWinsOverAnotherVenueNamedEarlierWhenTheTextNamesBoth() {
        String text = "Зимний книжный фестиваль уже рядом! Центр современной культуры «Смена» отпразднует 13-летие. "
                + "Фестиваль организован «Сменой» и Национальной библиотекой РТ";

        assertThat(factory.create(text, DEC_5, DEC_6, LIBRARY, venues).venueId()).isEqualTo(LIBRARY);
        assertThat(factory.create(text, DEC_5, DEC_6, null, venues).venueId()).isEqualTo(SMENA);
    }

    @Test
    void sourceVenueIsTheFallbackWhenTheTextNamesNoVenue() {
        assertThat(factory.create("Сегодня в баре играет винил. Начало в 21:00", DEC_5, null, LIBRARY, venues).venueId())
                .isEqualTo(LIBRARY);
        assertThat(factory.create("Сегодня в баре играет винил. Начало в 21:00", DEC_5, null, null, venues).venueId())
                .isNull();
    }

    @Test
    void anotherVenueInTheTextOverridesTheSourceVenueThatIsNotNamed() {
        assertThat(factory.create("Едем в гости: Центр современной культуры «Смена», 18:00", DEC_5, null, LIBRARY, venues).venueId())
                .isEqualTo(SMENA);
    }
}
