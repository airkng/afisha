package ru.app.sources.telegram.services.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.app.classification.service.RawItemClassificationService;
import ru.app.persistence.RawItemEntity;
import ru.app.persistence.SourceEntity;
import ru.app.persistence.enums.SourceTransport;
import ru.app.persistence.repository.RawItemRepository;
import ru.app.persistence.repository.SourceRepository;
import ru.app.sources.telegram.dto.IngestedPost;
import ru.app.sources.telegram.dto.TelegramPost;
import ru.app.sources.telegram.utils.PostContentHasher;
import ru.app.sources.telegram.utils.TelegramChannelFetcher;
import ru.app.sources.telegram.utils.TelegramChannelParser;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Fetches and parses one Telegram source, persists every post as a
 * {@link RawItemEntity} with a status set by the classification rules,
 * and returns only the posts a caller actually needs to act on: new ones,
 * and ones whose text changed since they were last saved.
 * <p>
 * {@code (source, externalId)} — not the content hash — decides whether a
 * post is "known"; the hash only decides, for an already-known post,
 * whether its content changed (an edited post) or is identical to what's
 * on file (skip it). This is what makes it safe to re-run the same
 * channel on every restart without re-pushing the same posts again.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TelegramPostIngestService {

    private final TelegramChannelFetcher fetcher;
    private final TelegramChannelParser parser;
    private final SourceRepository sourceRepository;
    private final RawItemRepository rawItemRepository;
    private final RawItemClassificationService classificationService;

    @Transactional
    public List<IngestedPost> fetchParseAndPersistNewOrChanged(Long sourceId) {
        SourceEntity source = sourceRepository.findById(sourceId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown source id " + sourceId));
        if (source.getTransport() != SourceTransport.TELEGRAM) {
            throw new IllegalArgumentException("Source %s is not a Telegram channel".formatted(source.getCode()));
        }

        // For a Telegram source the code is the channel username.
        String channel = source.getCode();
        String html = fetcher.fetchHtml(channel); //Скачивает html
        List<TelegramPost> posts = parser.parse(channel, html); //Парсит посты

        List<IngestedPost> newOrChanged = new ArrayList<>();
        int unchanged = 0;

        for (TelegramPost post : posts) {
            String hash = PostContentHasher.sha256Hex(post.text());
            Optional<RawItemEntity> existing = rawItemRepository.findBySourceIdAndExternalId(source.getId(), post.postId());

            if (existing.isEmpty()) {
                RawItemEntity created = toNewEntity(source, post, hash);
                rawItemRepository.save(created);
                newOrChanged.add(new IngestedPost(post, created.getStatus()));
            } else if (!existing.get().getContentHash().equals(hash)) {
                log.info("Post {} changed since last parse — updating stored copy", post.postId());
                applyChanges(existing.get(), post, hash);
                newOrChanged.add(new IngestedPost(post, existing.get().getStatus()));
            } else {
                // The text is the same, but the date extractors may have learned something since it was saved.
                existing.get().setEventDate(post.eventDate().orElse(null));
                existing.get().setEventDateTo(post.eventDateTo().orElse(null));
                unchanged++;
            }
        }

        source.setLastCheckedAt(Instant.now());

        log.info("Channel {}: {} total posts, {} new/changed, {} already up to date",
                channel, posts.size(), newOrChanged.size(), unchanged);

        return newOrChanged;
    }

    private RawItemEntity toNewEntity(SourceEntity source, TelegramPost post, String hash) {
        RawItemEntity entity = new RawItemEntity();
        entity.setSource(source);
        entity.setExternalId(post.postId());
        applyChanges(entity, post, hash);
        return entity;
    }

    /** Copies the post onto the entity and classifies it anew: an edit can turn a post into an announcement or back. */
    private void applyChanges(RawItemEntity entity, TelegramPost post, String hash) {
        entity.setText(post.text());
        entity.setPublishedAt(post.publishedAt());
        entity.setEventDate(post.eventDate().orElse(null));
        entity.setEventDateTo(post.eventDateTo().orElse(null));
        entity.setUrl(post.url());
        entity.setContentHash(hash);
        classificationService.classify(entity);
    }
}
