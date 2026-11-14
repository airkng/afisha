package ru.app.bot;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import ru.app.bot.service.TelegramSender;
import ru.app.config.TelegramProperties;
import ru.app.persistence.SourceEntity;
import ru.app.persistence.enums.SourceKind;
import ru.app.persistence.enums.SourceTransport;
import ru.app.persistence.repository.SourceRepository;
import ru.app.sources.telegram.TelegramPostIngestService;
import ru.app.sources.telegram.dto.TelegramPost;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

/**
 * Manual-verification step: on startup, goes through every enabled
 * Telegram source in the {@code source} table, persists its posts via
 * {@link TelegramPostIngestService} (which also dedups by
 * {@code (source, externalId)} + content hash — see that class), and
 * pushes to the configured chat one message per new-or-changed post whose
 * event date resolved to today or later.
 * <p>
 * Everything else is dropped on purpose and only counted in the log:
 * posts whose event date is already in the past, and posts with no
 * resolved date. The latter is an agreed v1 decision (architecture doc,
 * "Отбор событий, склейка и места"): the digest is filled by the number
 * of sources rather than by squeezing every post, so undated posts are
 * ignored instead of being summarised in the chat.
 * <p>
 * Posts of {@link SourceKind#EDITORIAL} sources are saved but never
 * pushed: they are articles about places, not events.
 * <p>
 * A source that fails (channel renamed, network error) is logged and
 * skipped; the rest still run.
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
    private final SourceRepository sourceRepository;
    private final TelegramSender telegramSender;
    private final TelegramProperties telegramProperties;

    @Override
    public void run(String... args) throws InterruptedException {
        List<SourceEntity> sources = sourceRepository.findByTransportAndEnabledTrueOrderByCode(SourceTransport.TELEGRAM);
        if (sources.isEmpty()) {
            log.warn("No enabled Telegram sources in the source table — nothing to verify");
            return;
        }

        LocalDate today = LocalDate.now(ZONE);

        for (SourceEntity source : sources) {
            try {
                verifySource(source, today);
            } catch (RuntimeException e) {
                log.error("Source {} failed, moving on to the next one", source.getCode(), e);
            }
        }
    }

    private void verifySource(SourceEntity source, LocalDate today) throws InterruptedException {
        List<TelegramPost> newOrChanged = ingestService.fetchParseAndPersistNewOrChanged(source.getId())
                .stream()
                .sorted(Comparator.comparing(TelegramPost::publishedAt).reversed())
                .toList();

        if (source.getKind() == SourceKind.EDITORIAL) {
            log.info("Source {}: {} new/changed saved, none pushed (editorial source)",
                    source.getCode(), newOrChanged.size());
            return;
        }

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

        log.info("Source {}: {} new/changed, {} pushed as upcoming, {} skipped (past), {} ignored (no date)",
                source.getCode(), newOrChanged.size(), sent, skippedPast, ignoredUndated);
    }

    private String toMessage(TelegramPost post) {
        String date = post.eventDate().map(LocalDate::toString).orElseThrow();
        return "🗓 " + date + "\n\n" + post.text() + "\n\n" + post.url();
    }
}
