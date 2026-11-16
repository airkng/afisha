package ru.app.sources.telegram.dto;

import ru.app.sources.telegram.services.EventDateExtractor;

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
 * {@code eventDate} is best-effort: resolved by the ordered chain of
 * {@link EventDateExtractor} implementations (explicit dd.mm dates first,
 * then relative Russian phrases). Empty means none of them found a
 * confident date (vague wording like "на выходных", etc.) — that is
 * exactly the case the architecture doc reserves for a future Claude
 * fallback, which is not wired up yet.
 * <p>
 * {@code eventDateTo} is the last day when the post names a run of days
 * ("25-26 сентября"), and empty for a one-day event.
 */
public record TelegramPost(
        String postId,
        String channel,
        String text,
        Instant publishedAt,
        Optional<LocalDate> eventDate,
        Optional<LocalDate> eventDateTo,
        String url
) {
}
