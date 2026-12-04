package ru.app.sources.site;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ru.app.classification.ScoringTestSupport;
import ru.app.classification.service.EventScorer;
import ru.app.classification.service.RawItemClassificationService;
import ru.app.classification.service.RawItemClassifierCreator;
import ru.app.persistence.RawItemEntity;
import ru.app.persistence.SourceEntity;
import ru.app.persistence.enums.ClassifiedBy;
import ru.app.persistence.enums.RawItemStatus;
import ru.app.persistence.enums.SourceKind;
import ru.app.persistence.enums.SourceTransport;
import ru.app.persistence.repository.RawItemRepository;
import ru.app.persistence.repository.SourceRepository;
import ru.app.sources.site.services.impl.KachalovAfficheParser;
import ru.app.sources.site.services.impl.SiteIngestService;
import ru.app.sources.site.utils.PageFetcher;
import ru.app.sources.telegram.utils.PostContentHasher;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SiteIngestServiceTest {

    private static final long SOURCE_ID = 7L;
    private static final String PAGE_URL = "https://teatrkachalov.ru/affiche/base/";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 4);

    private final PageFetcher pageFetcher = mock(PageFetcher.class);
    private final SourceRepository sourceRepository = mock(SourceRepository.class);
    private final RawItemRepository rawItemRepository = mock(RawItemRepository.class);
    private final KachalovAfficheParser parser = new KachalovAfficheParser();

    // The real classification with the production rules: an AFISHA source must make every entry an event.
    private final RawItemClassificationService classificationService = new RawItemClassificationService(
            new RawItemClassifierCreator(new EventScorer(ScoringTestSupport.productionRules())), rawItemRepository);

    private final SiteIngestService service = new SiteIngestService(
            pageFetcher, List.of(parser), sourceRepository, rawItemRepository, classificationService);

    @Test
    void storesEveryPerformanceAsAnEventAndRemembersTheListingHash() {
        SourceEntity source = theatre();
        when(sourceRepository.findById(SOURCE_ID)).thenReturn(Optional.of(source));
        when(pageFetcher.fetch(PAGE_URL)).thenReturn(fixture());
        when(rawItemRepository.findBySourceIdAndExternalId(any(), anyString())).thenReturn(Optional.empty());

        int newOrChanged = service.ingest(SOURCE_ID, TODAY);

        assertThat(newOrChanged).isEqualTo(5);
        ArgumentCaptor<RawItemEntity> saved = ArgumentCaptor.forClass(RawItemEntity.class);
        verify(rawItemRepository, times(5)).save(saved.capture());

        RawItemEntity first = saved.getAllValues().get(0);
        assertThat(first.getSource()).isSameAs(source);
        assertThat(first.getExternalId()).isEqualTo("4321/2026-12-01");
        assertThat(first.getTitle()).isEqualTo("Ревизор");
        assertThat(first.getEventDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(first.getPublishedAt()).isNull();
        assertThat(first.getStatus()).isEqualTo(RawItemStatus.EVENT);
        assertThat(first.getClassifiedBy()).isEqualTo(ClassifiedBy.RULES);

        assertThat(source.getLastFetchHash()).isNotNull();
        assertThat(source.getLastCheckedAt()).isNotNull();
    }

    @Test
    void unchangedListingIsNotParsedAgain() {
        SourceEntity source = theatre();
        String page = fixture();
        source.setLastFetchHash(PostContentHasher.sha256Hex(parser.listingHtml(org.jsoup.Jsoup.parse(page, PAGE_URL))));
        when(sourceRepository.findById(SOURCE_ID)).thenReturn(Optional.of(source));
        // the page differs outside the listing, as it does on every request
        when(pageFetcher.fetch(PAGE_URL)).thenReturn(page.replace("a1b2c3d4e5f6", "ffffffffffff"));

        int newOrChanged = service.ingest(SOURCE_ID, TODAY);

        assertThat(newOrChanged).isEqualTo(0);
        verifyNoInteractions(rawItemRepository);
        assertThat(source.getLastCheckedAt()).isNotNull();
    }

    @Test
    void knownEntryWithTheSameContentIsLeftAlone() {
        SourceEntity source = theatre();
        when(sourceRepository.findById(SOURCE_ID)).thenReturn(Optional.of(source));
        when(pageFetcher.fetch(PAGE_URL)).thenReturn(fixture());
        when(rawItemRepository.findBySourceIdAndExternalId(any(), anyString())).thenReturn(Optional.empty());
        RawItemEntity stored = new RawItemEntity();
        stored.setContentHash(PostContentHasher.sha256Hex(
                "Ревизор\nРевизор. Н.В.Гоголь, комедия в двух действиях. Основная сцена, 12+"));
        when(rawItemRepository.findBySourceIdAndExternalId(SOURCE_ID, "4321/2026-12-01")).thenReturn(Optional.of(stored));

        int newOrChanged = service.ingest(SOURCE_ID, TODAY);

        assertThat(newOrChanged).isEqualTo(4);
        verify(rawItemRepository, times(4)).save(any());
        assertThat(stored.getStatus()).isEqualTo(RawItemStatus.UNKNOWN);
    }

    @Test
    void sourceWithoutAParserIsAnError() {
        SourceEntity other = theatre();
        other.setCode("tatfil");
        when(sourceRepository.findById(SOURCE_ID)).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.ingest(SOURCE_ID, TODAY)).isInstanceOf(IllegalStateException.class);
        verify(pageFetcher, never()).fetch(anyString());
    }

    @Test
    void telegramSourceIsRejected() {
        SourceEntity channel = theatre();
        channel.setTransport(SourceTransport.TELEGRAM);
        when(sourceRepository.findById(SOURCE_ID)).thenReturn(Optional.of(channel));

        assertThatThrownBy(() -> service.ingest(SOURCE_ID, TODAY)).isInstanceOf(IllegalArgumentException.class);
    }

    private SourceEntity theatre() {
        SourceEntity source = new SourceEntity();
        source.setId(SOURCE_ID);
        source.setCode(KachalovAfficheParser.SOURCE_CODE);
        source.setName("Театр им. Качалова");
        source.setTransport(SourceTransport.SITE);
        source.setKind(SourceKind.AFISHA);
        source.setUrl(PAGE_URL);
        return source;
    }

    private String fixture() {
        try (InputStream in = getClass().getResourceAsStream("/sites/kachalov-affiche.html")) {
            if (in == null) {
                throw new IllegalStateException("sites/kachalov-affiche.html is not on the classpath");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
