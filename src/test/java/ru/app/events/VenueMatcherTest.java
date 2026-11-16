package ru.app.events;

import org.junit.jupiter.api.Test;
import ru.app.events.service.VenueMatcher;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class VenueMatcherTest {

    private static final long LIBRARY = 1L;
    private static final long BAR = 2L;
    private static final long SURF_SUNSET = 3L;
    private static final long SURF_SAVE_IN = 4L;

    private final VenueMatcher matcher = new VenueMatcher(Map.of(
            LIBRARY, List.of("национальн библиотек", "нб рт"),
            BAR, List.of("бар фомин", "фомин бар"),
            SURF_SUNSET, List.of("surf coffee sunset"),
            SURF_SAVE_IN, List.of("surf coffee save in")));

    @Test
    void aliasMatchesAnyCaseFormOfItsWords() {
        assertThat(matcher.find("Встреча пройдёт в Национальной библиотеке уже в понедельник")).contains(LIBRARY);
        assertThat(matcher.find("Национальная библиотека РТ приглашает")).contains(LIBRARY);
    }

    @Test
    void quotesAndSignsBetweenTheWordsDoNotMatter() {
        assertThat(matcher.find("Место встречи: бар \"Фомин\", Профсоюзная, 12")).contains(BAR);
        assertThat(matcher.find("приходите в бар «Фомин»")).contains(BAR);
        assertThat(matcher.find("Surf Coffee® × Sunset ул. Подлужная, 1")).contains(SURF_SUNSET);
        assertThat(matcher.find("Surf Coffee ® × Save In Алексея Козина, 2")).contains(SURF_SAVE_IN);
    }

    @Test
    void aliasMatchesOnlyFromTheStartOfAWord() {
        assertThat(matcher.find("у нас минибар фоминых нет")).isEmpty();
    }

    @Test
    void venueMentionedFirstWins() {
        assertThat(matcher.find("Сначала бар Фомин, потом Национальная библиотека")).contains(BAR);
    }

    @Test
    void mentionsFindsAVenueAnywhereInTheText() {
        String text = "Сначала бар Фомин, потом Национальная библиотека";

        assertThat(matcher.mentions(text, LIBRARY)).isTrue();
        assertThat(matcher.mentions(text, SURF_SUNSET)).isFalse();
    }

    @Test
    void textWithoutKnownVenuesGivesNothing() {
        assertThat(matcher.find("Ждём всех на набережной")).isEmpty();
    }
}
