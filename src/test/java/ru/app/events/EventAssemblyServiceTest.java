package ru.app.events;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ru.app.events.service.EventAssemblyService;
import ru.app.events.service.EventDraftFactory;
import ru.app.events.service.EventDuplicateRule;
import ru.app.events.service.EventTimeExtractor;
import ru.app.events.service.EventTitleExtractor;
import ru.app.events.service.TitleSimilarity;
import ru.app.persistence.EventEntity;
import ru.app.persistence.EventMentionEntity;
import ru.app.persistence.RawItemEntity;
import ru.app.persistence.SourceEntity;
import ru.app.persistence.VenueEntity;
import ru.app.persistence.enums.RawItemStatus;
import ru.app.persistence.repository.EventMentionRepository;
import ru.app.persistence.repository.EventRepository;
import ru.app.persistence.repository.RawItemRepository;
import ru.app.persistence.repository.VenueAliasRepository;
import ru.app.persistence.repository.VenueRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EventAssemblyServiceTest {

    private final RawItemRepository rawItemRepository = mock(RawItemRepository.class);
    private final EventRepository eventRepository = mock(EventRepository.class);
    private final EventMentionRepository eventMentionRepository = mock(EventMentionRepository.class);
    private final VenueRepository venueRepository = mock(VenueRepository.class);
    private final VenueAliasRepository venueAliasRepository = mock(VenueAliasRepository.class);

    // The real title, time and duplicate logic: only the database is replaced.
    private final EventAssemblyService service = new EventAssemblyService(
            rawItemRepository, eventRepository, eventMentionRepository, venueRepository, venueAliasRepository,
            new EventDraftFactory(new EventTitleExtractor(), new EventTimeExtractor()),
            new EventDuplicateRule(new TitleSimilarity()));

    @Test
    void itemAboutANewEventCreatesItAndBecomesItsPrimaryMention() {
        LocalDate nov13 = LocalDate.of(2026, 11, 13);
        RawItemEntity item = item("ШАХМАТНЫЙ КЛУБ Пятница // 13 ноября // 19.00 Играем блиц-партии", nov13, null);
        when(rawItemRepository.findWithStatusAndDateButNoEvent(RawItemStatus.EVENT)).thenReturn(List.of(item));
        when(eventRepository.save(any(EventEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        int created = service.assemblePending();

        assertThat(created).isEqualTo(1);

        ArgumentCaptor<EventEntity> event = ArgumentCaptor.forClass(EventEntity.class);
        verify(eventRepository).save(event.capture());
        assertThat(event.getValue().getTitle()).isEqualTo("Шахматный клуб");
        assertThat(event.getValue().getDateFrom()).isEqualTo(nov13);
        assertThat(event.getValue().getDateTo()).isNull();
        assertThat(event.getValue().getStartTime()).isEqualTo(LocalTime.of(19, 0));
        assertThat(event.getValue().getVenue()).isNull();

        ArgumentCaptor<EventMentionEntity> mention = ArgumentCaptor.forClass(EventMentionEntity.class);
        verify(eventMentionRepository).save(mention.capture());
        assertThat(mention.getValue().getEvent()).isSameAs(event.getValue());
        assertThat(mention.getValue().getRawItem()).isSameAs(item);
        assertThat(mention.getValue().isPrimary()).isTrue();
    }

    @Test
    void reminderAboutAKnownEventJoinsItInsteadOfCreatingADuplicate() {
        LocalDate aug29 = LocalDate.of(2026, 8, 29);
        VenueEntity library = new VenueEntity();
        library.setId(1L);

        EventEntity announced = new EventEntity();
        announced.setTitle("Дания Жанси станет приглашённым гостем клуба «Лучше обсудим книги» на следующей неделе");
        announced.setDateFrom(aug29);
        announced.setStartTime(LocalTime.of(14, 0));
        announced.setVenue(library);

        RawItemEntity reminder = item(
                "Дания Жанси напоминает, что уже завтра присоединится к встрече клуба «Лучше обсудим книги»! 29.08 14:00",
                aug29, library);
        when(rawItemRepository.findWithStatusAndDateButNoEvent(RawItemStatus.EVENT)).thenReturn(List.of(reminder));
        when(eventRepository.findOverlapping(aug29, aug29)).thenReturn(List.of(announced));

        int created = service.assemblePending();

        assertThat(created).isEqualTo(0);
        verify(eventRepository, never()).save(any());

        ArgumentCaptor<EventMentionEntity> mention = ArgumentCaptor.forClass(EventMentionEntity.class);
        verify(eventMentionRepository).save(mention.capture());
        assertThat(mention.getValue().getEvent()).isSameAs(announced);
        assertThat(mention.getValue().getRawItem()).isSameAs(reminder);
        assertThat(mention.getValue().isPrimary()).isFalse();
    }

    private RawItemEntity item(String text, LocalDate eventDate, VenueEntity sourceDefaultVenue) {
        SourceEntity source = new SourceEntity();
        source.setDefaultVenue(sourceDefaultVenue);

        RawItemEntity item = new RawItemEntity();
        item.setSource(source);
        item.setText(text);
        item.setEventDate(eventDate);
        item.setStatus(RawItemStatus.EVENT);
        return item;
    }
}
