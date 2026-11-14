package ru.app.sources.telegram;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ru.app.persistence.RawItemEntity;
import ru.app.persistence.SourceEntity;
import ru.app.persistence.enums.RawItemStatus;
import ru.app.persistence.enums.SourceKind;
import ru.app.persistence.enums.SourceTransport;
import ru.app.persistence.repository.RawItemRepository;
import ru.app.persistence.repository.SourceRepository;
import ru.app.sources.telegram.dto.TelegramPost;
import ru.app.sources.telegram.utils.PostContentHasher;
import ru.app.sources.telegram.utils.TelegramChannelFetcher;
import ru.app.sources.telegram.utils.TelegramChannelParser;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TelegramPostIngestServiceTest {

    private static final long SOURCE_ID = 1L;
    private static final String CHANNEL = "surfcoffeekzn";
    private static final String HTML = "<html></html>";

    private final TelegramChannelFetcher fetcher = mock(TelegramChannelFetcher.class);
    private final TelegramChannelParser parser = mock(TelegramChannelParser.class);
    private final SourceRepository sourceRepository = mock(SourceRepository.class);
    private final RawItemRepository rawItemRepository = mock(RawItemRepository.class);

    private final TelegramPostIngestService service =
            new TelegramPostIngestService(fetcher, parser, sourceRepository, rawItemRepository);

    @Test
    void savesNewPostAsUnclassifiedRawItemAndReturnsIt() {
        SourceEntity source = telegramSource();
        TelegramPost post = post("Дегустация кофе 15.11");
        givenChannelReturns(source, post);
        when(rawItemRepository.findBySourceIdAndExternalId(SOURCE_ID, post.postId())).thenReturn(Optional.empty());

        List<TelegramPost> result = service.fetchParseAndPersistNewOrChanged(SOURCE_ID);

        assertThat(result).containsExactly(post);

        ArgumentCaptor<RawItemEntity> saved = ArgumentCaptor.forClass(RawItemEntity.class);
        verify(rawItemRepository).save(saved.capture());
        assertThat(saved.getValue().getSource()).isSameAs(source);
        assertThat(saved.getValue().getExternalId()).isEqualTo("surfcoffeekzn/101");
        assertThat(saved.getValue().getText()).isEqualTo("Дегустация кофе 15.11");
        assertThat(saved.getValue().getEventDate()).isEqualTo(LocalDate.of(2026, 11, 15));
        assertThat(saved.getValue().getContentHash()).isEqualTo(PostContentHasher.sha256Hex(post.text()));
        assertThat(saved.getValue().getStatus()).isEqualTo(RawItemStatus.UNKNOWN);
        assertThat(source.getLastCheckedAt()).isNotNull();
    }

    @Test
    void skipsPostWhoseTextDidNotChange() {
        SourceEntity source = telegramSource();
        TelegramPost post = post("Дегустация кофе 15.11");
        givenChannelReturns(source, post);
        RawItemEntity stored = storedItem(post.text());
        when(rawItemRepository.findBySourceIdAndExternalId(SOURCE_ID, post.postId())).thenReturn(Optional.of(stored));

        List<TelegramPost> result = service.fetchParseAndPersistNewOrChanged(SOURCE_ID);

        assertThat(result).isEmpty();
        verify(rawItemRepository, never()).save(any());
    }

    @Test
    void updatesStoredCopyAndReturnsPostWhenTextChanged() {
        SourceEntity source = telegramSource();
        TelegramPost edited = post("Дегустация кофе переносится на 16.11");
        givenChannelReturns(source, edited);
        RawItemEntity stored = storedItem("Дегустация кофе 15.11");
        when(rawItemRepository.findBySourceIdAndExternalId(SOURCE_ID, edited.postId())).thenReturn(Optional.of(stored));

        List<TelegramPost> result = service.fetchParseAndPersistNewOrChanged(SOURCE_ID);

        assertThat(result).containsExactly(edited);
        assertThat(stored.getText()).isEqualTo(edited.text());
        assertThat(stored.getContentHash()).isEqualTo(PostContentHasher.sha256Hex(edited.text()));
    }

    @Test
    void rejectsSourceThatIsNotATelegramChannel() {
        SourceEntity site = telegramSource();
        site.setTransport(SourceTransport.SITE);
        when(sourceRepository.findById(SOURCE_ID)).thenReturn(Optional.of(site));

        assertThatThrownBy(() -> service.fetchParseAndPersistNewOrChanged(SOURCE_ID))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(fetcher);
    }

    private void givenChannelReturns(SourceEntity source, TelegramPost post) {
        when(sourceRepository.findById(SOURCE_ID)).thenReturn(Optional.of(source));
        when(fetcher.fetchHtml(CHANNEL)).thenReturn(HTML);
        when(parser.parse(CHANNEL, HTML)).thenReturn(List.of(post));
    }

    private SourceEntity telegramSource() {
        SourceEntity source = new SourceEntity();
        source.setId(SOURCE_ID);
        source.setCode(CHANNEL);
        source.setName(CHANNEL);
        source.setTransport(SourceTransport.TELEGRAM);
        source.setKind(SourceKind.MIXED_FEED);
        source.setUrl("https://t.me/" + CHANNEL);
        return source;
    }

    private TelegramPost post(String text) {
        return new TelegramPost(
                CHANNEL + "/101",
                CHANNEL,
                text,
                Instant.parse("2026-11-10T14:05:00Z"),
                Optional.of(LocalDate.of(2026, 11, 15)),
                "https://t.me/" + CHANNEL + "/101"
        );
    }

    private RawItemEntity storedItem(String text) {
        RawItemEntity item = new RawItemEntity();
        item.setExternalId(CHANNEL + "/101");
        item.setText(text);
        item.setContentHash(PostContentHasher.sha256Hex(text));
        return item;
    }
}
