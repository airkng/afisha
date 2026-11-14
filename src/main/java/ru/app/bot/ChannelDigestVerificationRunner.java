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
import java.util.Comparator;
import java.util.List;

/**
 * Manual-verification step: on startup, fetches every channel in
 * {@code telegram.channels}, persists its posts via
 * {@link TelegramPostIngestService} (which also dedups by {@code
 * (channel, postId)} + content hash — see that class), and pushes to the
 * configured chat one message per new-or-changed post whose event date
 * resolved to today or later.
 * <p>
 * Everything else is dropped on purpose and only counted in the log:
 * posts whose event date is already in the past, and posts with no
 * resolved date. The latter is an agreed v1 decision (architecture doc,
 * "Отбор событий, склейка и места"): the digest is filled by the number
 * of sources rather than by squeezing every post, so undated posts are
 * ignored instead of being summarised in the chat.
 * <p>
 * Still active only on the "local" profile, and still meant to be
 * replaced by a real scheduler.
 */
@Component
@Profile("local")
@RequiredArgsConstructor
@Slf4j
public class ChannelDigestVerificationRunner implements CommandLineRunner {

    private static final long DELAY_BETWEEN_MESSAGES_MS = 400;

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

        for (String channel : channels) {
            verifyChannel(channel, today);
        }
    }

    private void verifyChannel(String channel, LocalDate today) throws InterruptedException {
        List<TelegramPost> newOrChanged = ingestService.fetchParseAndPersistNewOrChanged(channel)
                .stream()
                .sorted(Comparator.comparing(TelegramPost::publishedAt).reversed())
                .toList();

        int sent = 0;
        int skippedPast = 0;
        int ignoredUndated = 0;

        for (TelegramPost post : newOrChanged) {
            if (post.eventDate().isEmpty()) {
                ignoredUndated++;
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

        log.info("Channel {}: {} new/changed, {} pushed as upcoming, {} skipped (past), {} ignored (no date)",
                channel, newOrChanged.size(), sent, skippedPast, ignoredUndated);
    }

    private String toMessage(TelegramPost post) {
        String date = post.eventDate().map(LocalDate::toString).orElseThrow();
        return "🗓 " + date + "\n\n" + post.text() + "\n\n" + post.url();
    }
}
