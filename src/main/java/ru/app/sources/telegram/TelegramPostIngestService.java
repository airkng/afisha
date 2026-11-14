package ru.app.sources.telegram;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.app.sources.telegram.dto.TelegramPost;
import ru.app.sources.telegram.persistence.TelegramPostEntity;
import ru.app.sources.telegram.persistence.repository.TelegramPostRepository;
import ru.app.sources.telegram.utils.PostContentHasher;
import ru.app.sources.telegram.utils.TelegramChannelFetcher;
import ru.app.sources.telegram.utils.TelegramChannelParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Fetches and parses a channel, persists every post, and returns only the
 * ones a caller actually needs to act on: new posts, and posts whose text
 * changed since they were last saved.
 * <p>
 * {@code (channel, postId)} — not the content hash — decides whether a
 * post is "known"; the hash only decides, for an already-known postId,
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
    private final TelegramPostRepository repository;

    @Transactional
    public List<TelegramPost> fetchParseAndPersistNewOrChanged(String channel) {
        String html = fetcher.fetchHtml(channel); //Скачивает html
        List<TelegramPost> posts = parser.parse(channel, html); //Парсит посты

        List<TelegramPost> newOrChanged = new ArrayList<>();
        int unchanged = 0;

        for (TelegramPost post : posts) {
            String hash = PostContentHasher.sha256Hex(post.text());
            Optional<TelegramPostEntity> existing = repository.findByChannelAndPostId(post.channel(), post.postId());

            if (existing.isEmpty()) {
                repository.save(toNewEntity(post, hash));
                newOrChanged.add(post);
            } else if (!existing.get().getContentHash().equals(hash)) {
                log.info("Post {} changed since last parse — updating stored copy", post.postId());
                applyChanges(existing.get(), post, hash);
                newOrChanged.add(post);
            } else {
                unchanged++;
            }
        }

        log.info("Channel {}: {} total posts, {} new/changed, {} already up to date",
                channel, posts.size(), newOrChanged.size(), unchanged);

        return newOrChanged;
    }

    private TelegramPostEntity toNewEntity(TelegramPost post, String hash) {
        TelegramPostEntity entity = new TelegramPostEntity();
        entity.setChannel(post.channel());
        entity.setPostId(post.postId());
        applyChanges(entity, post, hash);
        return entity;
    }

    private void applyChanges(TelegramPostEntity entity, TelegramPost post, String hash) {
        entity.setText(post.text());
        entity.setPublishedAt(post.publishedAt());
        entity.setEventDate(post.eventDate().orElse(null));
        entity.setUrl(post.url());
        entity.setContentHash(hash);
    }
}
