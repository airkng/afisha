package ru.app.events;

import org.junit.jupiter.api.Test;
import ru.app.events.dto.EventDraft;
import ru.app.events.service.EventDuplicateRule;
import ru.app.events.service.TitleSimilarity;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class EventDuplicateRuleTest {

    private static final long LIBRARY = 1L;
    private static final long BAR = 2L;
    private static final LocalDate AUG_29 = LocalDate.of(2026, 8, 29);
    private static final LocalTime TWO_PM = LocalTime.of(14, 0);

    private final TitleSimilarity similarity = new TitleSimilarity();
    private final EventDuplicateRule rule = new EventDuplicateRule(similarity);

    @Test
    void announcementAndItsReminderAtTheSameVenueAreOneEvent() {
        EventDraft announcement = draft("Дания Жанси станет приглашённым гостем клуба «Лучше обсудим книги» на следующей неделе",
                AUG_29, null, TWO_PM, LIBRARY);
        EventDraft reminder = draft("Дания Жанси напоминает, что уже завтра присоединится к встрече клуба «Лучше обсудим книги»!",
                AUG_29, null, TWO_PM, LIBRARY);

        assertThat(rule.isSameEvent(announcement, reminder)).isTrue();
    }

    @Test
    void sameVenueAndTimeAloneDoNotMakeOneEvent() {
        EventDraft lecture = draft("Юлия Глазырина расскажет о необычной архитектуре разных эпох", AUG_29, null, TWO_PM, LIBRARY);
        EventDraft bookClub = draft("На встрече клуба «Лучше обсудим книги» поговорим о романе Ребекки Куанг", AUG_29, null, TWO_PM, LIBRARY);

        assertThat(rule.isSameEvent(lecture, bookClub)).isFalse();
    }

    @Test
    void differentDatesAreDifferentEvents() {
        EventDraft friday = draft("Шахматный клуб", LocalDate.of(2026, 11, 13), null, null, null);
        EventDraft saturday = draft("Шахматный клуб", LocalDate.of(2026, 11, 14), null, null, null);

        assertThat(rule.isSameEvent(friday, saturday)).isFalse();
    }

    @Test
    void differentKnownVenuesOrTimesAreDifferentEvents() {
        EventDraft atLibrary = draft("Шахматный клуб", AUG_29, null, TWO_PM, LIBRARY);

        assertThat(rule.isSameEvent(atLibrary, draft("Шахматный клуб", AUG_29, null, TWO_PM, BAR))).isFalse();
        assertThat(rule.isSameEvent(atLibrary, draft("Шахматный клуб", AUG_29, null, LocalTime.of(18, 0), LIBRARY))).isFalse();
    }

    @Test
    void withUnknownVenueOnlyNearlyIdenticalTitlesMerge() {
        EventDraft withVenue = draft("Дарим подарки к самому большому Зимнему книжному фестивалю", AUG_29, null, null, LIBRARY);

        assertThat(rule.isSameEvent(withVenue, draft("Дарим подарки к самому большому Зимнему книжному фестивалю!", AUG_29, null, null, null)))
                .isTrue();
        assertThat(rule.isSameEvent(withVenue, draft("Четырнадцатый Зимний книжный фестиваль уже рядом!", AUG_29, null, null, null)))
                .isFalse();
    }

    @Test
    void oneDayEventInsideAFestivalAtTheSameVenueJoinsIt() {
        EventDraft festival = draft("Четырнадцатый Зимний книжный фестиваль уже рядом!",
                LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 6), null, LIBRARY);
        EventDraft secondDay = draft("Дарим подарки к самому большому Зимнему книжному фестивалю за всю его историю!",
                LocalDate.of(2026, 12, 6), null, null, LIBRARY);

        assertThat(rule.isSameEvent(festival, secondDay)).isTrue();
    }

    @Test
    void similarityIgnoresCaseEndingsAndShortWords() {
        assertThat(similarity.between("Зимнему книжному фестивалю", "Зимний книжный фестиваль")).isEqualTo(1.0);
        assertThat(similarity.between("Шахматный клуб", "Клуб вязания")).isEqualTo(1.0 / 3);
        assertThat(similarity.between("Шахматный клуб", "")).isEqualTo(0.0);
    }

    private EventDraft draft(String title, LocalDate from, LocalDate to, LocalTime time, Long venueId) {
        return new EventDraft(title, from, to, time, venueId);
    }
}
