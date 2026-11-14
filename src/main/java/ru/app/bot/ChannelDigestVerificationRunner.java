package ru.app.bot;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import ru.app.bot.service.TelegramSender;
import ru.app.config.TelegramProperties;
import ru.app.sources.telegram.dto.TelegramPost;
import ru.app.sources.telegram.utils.TelegramChannelFetcher;
import ru.app.sources.telegram.utils.TelegramChannelParser;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Temporary manual-verification step: on startup, fetches every channel in
 * {@code telegram.channels}, parses its recent posts and pushes to the
 * configured chat:
 * <ul>
 *   <li>one message per post whose event date resolved to today or later;</li>
 *   <li>everything with no resolved date, batched into one (or a few, if
 *       there are a lot) summary messages so the chat isn't flooded;</li>
 *   <li>nothing for posts whose event date is already in the past.</li>
 * </ul>
 * This exists to eyeball parser + date-extractor quality against real
 * channels before persistence/dedup is built on top. Active only on the
 * "local" profile. Delete this class (or just its {@code @Profile}) once
 * channel polling moves to a real scheduler backed by the database —
 * otherwise it re-pushes the same recent posts on every restart.
 */
@Component
@Profile("local")
@RequiredArgsConstructor
@Slf4j
public class ChannelDigestVerificationRunner implements CommandLineRunner {

    // t.me/s/<channel> returns a fixed-size page of the most recent posts
    // (no date window, no official pagination without walking `?before=`
    // ids) — this is NOT "posts from the last week". See TelegramChannelFetcher.
    private static final int MAX_POSTS_PER_CHANNEL = 10;
    private static final long DELAY_BETWEEN_MESSAGES_MS = 400;
    private static final int UNDATED_PREVIEW_LENGTH = 80;
    private static final int UNDATED_CHUNK_SIZE = 15;

    // Kazan runs on Moscow time (UTC+3, no separate tz entry needed).
    private static final ZoneId ZONE = ZoneId.of("Europe/Moscow");

    private final TelegramChannelFetcher fetcher;
    private final TelegramChannelParser parser;
    private final TelegramSender telegramSender;
    private final TelegramProperties telegramProperties;

    @Override
    public void run(String... args) throws InterruptedException {
        List<String> channels = telegramProperties.getChannels();
        if (channels == null || channels.isEmpty()) {
            log.warn("telegram.channels is empty — nothing to verify");
            return;
        }

        LocalDate today = LocalDate.now(ZONE);
        List<TelegramPost> undated = new ArrayList<>();

        for (String channel : channels) {
            verifyChannel(channel, today, undated);
        }

        sendUndatedSummary(undated);
    }

    private void verifyChannel(String channel, LocalDate today, List<TelegramPost> undatedSink) throws InterruptedException {
        String html = fetcher.fetchHtml(channel);
        List<TelegramPost> posts = parser.parse(channel, html);

        List<TelegramPost> recent = posts.stream()
                .sorted(Comparator.comparing(TelegramPost::publishedAt).reversed())
                .limit(MAX_POSTS_PER_CHANNEL)
                .toList();

        int sent = 0;
        int skippedPast = 0;

        for (TelegramPost post : recent) {
            if (post.eventDate().isEmpty()) {
                undatedSink.add(post);
                continue;
            }
            if (post.eventDate().get().isBefore(today)) {
                skippedPast++;
                continue;
            }
            telegramSender.send(toMessage(post), telegramProperties.getChatId());
            sent++;
            Thread.sleep(DELAY_BETWEEN_MESSAGES_MS);
        }

        log.info("Channel {}: {} total, {} pushed as upcoming, {} skipped (past), {} undated",
                channel, recent.size(), sent, skippedPast, recent.size() - sent - skippedPast);
    }

    private void sendUndatedSummary(List<TelegramPost> undated) throws InterruptedException {
        if (undated.isEmpty()) {
            return;
        }

        for (int from = 0; from < undated.size(); from += UNDATED_CHUNK_SIZE) {
            List<TelegramPost> chunk = undated.subList(from, Math.min(from + UNDATED_CHUNK_SIZE, undated.size()));
            telegramSender.send(toUndatedSummaryMessage(chunk, undated.size(), from), telegramProperties.getChatId());
            Thread.sleep(DELAY_BETWEEN_MESSAGES_MS);
        }
    }

    private String toMessage(TelegramPost post) {
        String date = post.eventDate().map(LocalDate::toString).orElseThrow();
        return "🗓 " + date + "\n\n" + post.text() + "\n\n" + post.url();
    }

    private String toUndatedSummaryMessage(List<TelegramPost> chunk, int totalCount, int chunkStartIndex) {
        StringBuilder sb = new StringBuilder("⚠️ Не удалось определить дату (" + totalCount + " постов):\n\n");
        for (int i = 0; i < chunk.size(); i++) {
            TelegramPost post = chunk.get(i);
            sb.append(chunkStartIndex + i + 1).append(". [").append(post.channel()).append("] ")
                    .append(preview(post.text())).append(" — ").append(post.url()).append('\n');
        }
        return sb.toString();
    }

    private String preview(String text) {
        String singleLine = text.replace('\n', ' ').trim();
        return singleLine.length() > UNDATED_PREVIEW_LENGTH
                ? singleLine.substring(0, UNDATED_PREVIEW_LENGTH) + "…"
                : singleLine;
    }
}
