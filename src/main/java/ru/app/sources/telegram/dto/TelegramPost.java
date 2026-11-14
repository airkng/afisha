package ru.app.sources.telegram.dto;

import ru.app.sources.telegram.services.impl.NumberDateExtractor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

/**
 * One post from a public Telegram channel's {@code t.me/s/<channel>} preview page.
 * <p>
 * {@code postId} is the stable {@code "<channel>/<n>"} key from the post's
 * {@code data-post} attribute — it survives edits, so it is the dedup key
 * (see the architecture doc, "Источники: Telegram"), not a content hash.
 * <p>
 * {@code eventDate} is best-effort: a dd.mm(.yyyy) date found in the free
 * text by {@link NumberDateExtractor}. Empty means the extractor could not
 * find a confident date (relative wording like "в субботу", multiple dates
 * in one post, etc.) — that is exactly the case the architecture doc
 * reserves for the future Claude fallback, which is not wired up yet.
 */
public record TelegramPost(
        String postId,
        String channel,
        String text,
        Instant publishedAt,
        Optional<LocalDate> eventDate,
        String url
) {
}
