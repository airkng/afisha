package ru.app.bot;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import ru.app.bot.service.TelegramSender;
import ru.app.config.TelegramProperties;
import ru.app.sources.telegram.TelegramPostIngestService;
import ru.app.sources.telegram.dto.TelegramPost;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Manual-verification step: on startup, fetches every channel in
 * {@code telegram.channels}, persists its posts via
 * {@link TelegramPostIngestService} (which also dedups by {@code
 * (channel, postId)} + content hash — see that class), and pushes to the
 * configured chat only what's new or changed since the last run:
 * <ul>
 *   <li>one message per post whose event date resolved to today or later;</li>
 *   <li>everything with no resolved date, batched into one (or a few, if
 *       there are a lot) summary messages so the chat isn't flooded;</li>
 *   <li>nothing for posts whose event date is already in the past.</li>
 * </ul>
 * Because persistence backs this now, re-running it doesn't re-push
 * identical old posts — only genuinely new/changed ones. Still active
 * only on the "local" profile, and still meant to be replaced by a real
 * scheduler once there's enough confidence in parsing quality.
 */
@Component
@Profile("local")
@RequiredArgsConstructor
@Slf4j
public class ChannelDigestVerificationRunner implements CommandLineRunner {

    private static final long DELAY_BETWEEN_MESSAGES_MS = 400;
    private static final int UNDATED_PREVIEW_LENGTH = 80;
    private static final int UNDATED_CHUNK_SIZE = 15;

    // Kazan runs on Moscow time (UTC+3, no separate tz entry needed).
    private static final ZoneId ZONE = ZoneId.of("Europe/Moscow");

    private final TelegramPostIngestService ingestService;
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
        List<TelegramPost> newOrChanged = ingestService.fetchParseAndPersistNewOrChanged(channel)
                .stream()
                .sorted(Comparator.comparing(TelegramPost::publishedAt).reversed())
                .toList();

        int sent = 0;
        int skippedPast = 0;

        for (TelegramPost post : newOrChanged) {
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

        log.info("Channel {}: {} new/changed, {} pushed as upcoming, {} skipped (past), {} undated",
                channel, newOrChanged.size(), sent, skippedPast, newOrChanged.size() - sent - skippedPast);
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
