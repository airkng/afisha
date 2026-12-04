package ru.app.sources.site.services.impl;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.app.classification.service.RawItemClassificationService;
import ru.app.persistence.RawItemEntity;
import ru.app.persistence.SourceEntity;
import ru.app.persistence.enums.SourceTransport;
import ru.app.persistence.repository.RawItemRepository;
import ru.app.persistence.repository.SourceRepository;
import ru.app.sources.site.dto.SiteItem;
import ru.app.sources.site.services.SiteEventParser;
import ru.app.sources.site.utils.PageFetcher;
import ru.app.sources.telegram.utils.PostContentHasher;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reads one site source and stores its entries as raw items.
 * <p>
 * The page is fetched every time, but parsed only when its listing has
 * changed since the last visit: the hash of the listing (not of the whole
 * page, which carries per-request tokens) is kept in
 * {@code source.last_fetch_hash}. Entries are then upserted by
 * {@code (source, externalId)} like Telegram posts, and classified — for
 * an AFISHA source that simply makes every entry an event.
 * <p>
 * Known limitation: an entry that disappears from the site (a cancelled
 * performance) is not removed, so its event stays.
 */
@Service
@Slf4j
public class SiteIngestService {

    private final PageFetcher pageFetcher;
    private final Map<String, SiteEventParser> parsersBySourceCode = new HashMap<>();
    private final SourceRepository sourceRepository;
    private final RawItemRepository rawItemRepository;
    private final RawItemClassificationService classificationService;

    public SiteIngestService(PageFetcher pageFetcher, List<SiteEventParser> parsers, SourceRepository sourceRepository,
                             RawItemRepository rawItemRepository, RawItemClassificationService classificationService) {
        this.pageFetcher = pageFetcher;
        for (SiteEventParser parser : parsers) {
            if (parsersBySourceCode.put(parser.sourceCode(), parser) != null) {
                throw new IllegalStateException("Two site parsers for source " + parser.sourceCode());
            }
        }
        this.sourceRepository = sourceRepository;
        this.rawItemRepository = rawItemRepository;
        this.classificationService = classificationService;
    }

    /** @return how many entries were new or changed; 0 when the listing has not changed since the last visit */
    @Transactional
    public int ingest(Long sourceId, LocalDate today) {
        SourceEntity source = sourceRepository.findById(sourceId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown source id " + sourceId));
        if (source.getTransport() != SourceTransport.SITE) {
            throw new IllegalArgumentException("Source %s is not a site".formatted(source.getCode()));
        }
        SiteEventParser parser = parsersBySourceCode.get(source.getCode());
        if (parser == null) {
            throw new IllegalStateException("No site parser for source " + source.getCode());
        }

        Document page = Jsoup.parse(pageFetcher.fetch(source.getUrl()), source.getUrl());
        source.setLastCheckedAt(Instant.now());

        String listingHash = PostContentHasher.sha256Hex(parser.listingHtml(page));
        if (listingHash.equals(source.getLastFetchHash())) {
            log.info("Site {}: listing unchanged since the last visit, not parsed", source.getCode());
            return 0;
        }

        int newOrChanged = 0;
        List<SiteItem> items = parser.parse(page, today);
        for (SiteItem item : items) {
            if (upsert(source, item)) {
                newOrChanged++;
            }
        }
        source.setLastFetchHash(listingHash);

        log.info("Site {}: {} entries, {} new or changed", source.getCode(), items.size(), newOrChanged);
        return newOrChanged;
    }

    /** @return true when the entry is new or its content changed */
    private boolean upsert(SourceEntity source, SiteItem item) {
        String hash = PostContentHasher.sha256Hex(item.title() + "\n" + item.text());
        Optional<RawItemEntity> existing = rawItemRepository.findBySourceIdAndExternalId(source.getId(), item.externalId());

        if (existing.isPresent() && existing.get().getContentHash().equals(hash)) {
            return false;
        }

        RawItemEntity entity = existing.orElseGet(() -> {
            RawItemEntity created = new RawItemEntity();
            created.setSource(source);
            created.setExternalId(item.externalId());
            return created;
        });
        entity.setTitle(item.title());
        entity.setText(item.text());
        entity.setUrl(item.url());
        entity.setEventDate(item.date());
        entity.setEventDateTo(null);
        entity.setContentHash(hash);
        classificationService.classify(entity);

        if (existing.isEmpty()) {
            rawItemRepository.save(entity);
        }
        return true;
    }
}
