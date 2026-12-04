package ru.app.bot;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import ru.app.bot.service.TelegramSender;
import ru.app.classification.service.RawItemClassificationService;
import ru.app.config.TelegramProperties;
import ru.app.events.dto.EventNotification;
import ru.app.events.service.EventAssemblyService;
import ru.app.events.service.EventNotificationService;
import ru.app.events.service.VenueDictionarySyncService;
import ru.app.persistence.SourceEntity;
import ru.app.persistence.enums.RawItemStatus;
import ru.app.persistence.enums.SourceTransport;
import ru.app.persistence.repository.SourceRepository;
import ru.app.sources.site.services.impl.SiteIngestService;
import ru.app.sources.telegram.dto.IngestedPost;
import ru.app.sources.telegram.services.impl.TelegramPostIngestService;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Manual-verification step, run on startup:
 * <ol>
 *   <li>the venue tables are brought in line with {@code venues.yaml};</li>
 *   <li>stored posts are re-classified, so an edit of
 *       {@code event-scoring.yaml} or of a source's kind applies to them;</li>
 *   <li>every enabled Telegram source is fetched and its posts saved
 *       ({@link TelegramPostIngestService}), and every enabled site source
 *       likewise ({@link SiteIngestService});</li>
 *   <li>posts classified as events and carrying a date become canonical
 *       events, duplicates joining the event they repeat
 *       ({@link EventAssemblyService});</li>
 *   <li>every event not announced yet that takes place within the next
 *       {@value #ANNOUNCE_DAYS_AHEAD} days is sent to the configured chat,
 *       once. Events further ahead wait for a later run — a theatre
 *       alone lists three months of performances.</li>
 * </ol>
 * What is sent is an event, not a post: a reminder or a repost of an
 * event already announced adds a mention to it and sends nothing.
 * <p>
 * A source that fails (channel renamed, network error) is logged and
 * skipped; the rest still run. If sending fails, the events not sent stay
 * pending and go out on the next run.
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
    static final int ANNOUNCE_DAYS_AHEAD = 7;

    // Kazan runs on Moscow time (UTC+3, no separate tz entry needed).
    private static final ZoneId ZONE = ZoneId.of("Europe/Moscow");

    private final TelegramPostIngestService ingestService;
    private final SiteIngestService siteIngestService;
    private final RawItemClassificationService classificationService;
    private final VenueDictionarySyncService venueDictionarySyncService;
    private final EventAssemblyService eventAssemblyService;
    private final EventNotificationService eventNotificationService;
    private final SourceRepository sourceRepository;
    private final TelegramSender telegramSender;
    private final TelegramProperties telegramProperties;

    @Override
    public void run(String... args) throws InterruptedException {
        List<SourceEntity> channels = sourceRepository.findByTransportAndEnabledTrueOrderByCode(SourceTransport.TELEGRAM);
        List<SourceEntity> sites = sourceRepository.findByTransportAndEnabledTrueOrderByCode(SourceTransport.SITE);
        if (channels.isEmpty() && sites.isEmpty()) {
            log.warn("No enabled sources in the source table — nothing to verify");
            return;
        }

        LocalDate today = LocalDate.now(ZONE);

        venueDictionarySyncService.sync();
        classificationService.reclassifyRuleBased();

        for (SourceEntity channel : channels) {
            try {
                ingest(channel);
            } catch (RuntimeException e) {
                log.error("Source {} failed, moving on to the next one", channel.getCode(), e);
            }
        }
        for (SourceEntity site : sites) {
            try {
                siteIngestService.ingest(site.getId(), today);
            } catch (RuntimeException e) {
                log.error("Site {} failed, moving on to the next one", site.getCode(), e);
            }
        }

        eventAssemblyService.assemblePending();
        announcePendingEvents(today);
    }

    private void ingest(SourceEntity source) {
        List<IngestedPost> newOrChanged = ingestService.fetchParseAndPersistNewOrChanged(source.getId());

        log.info("Source {}: {} new/changed — {} events, {} grey zone, {} not events",
                source.getCode(), newOrChanged.size(),
                count(newOrChanged, RawItemStatus.EVENT),
                count(newOrChanged, RawItemStatus.UNKNOWN),
                count(newOrChanged, RawItemStatus.NOT_EVENT));
    }

    private long count(List<IngestedPost> posts, RawItemStatus status) {
        return posts.stream().filter(post -> post.status() == status).count();
    }

    private void announcePendingEvents(LocalDate today) throws InterruptedException {
        List<EventNotification> notifications = eventNotificationService.pending(today, today.plusDays(ANNOUNCE_DAYS_AHEAD - 1));

        for (EventNotification notification : notifications) {
            telegramSender.send(notification.message(), telegramProperties.getChatId());
            eventNotificationService.markNotified(notification.eventId());
            Thread.sleep(DELAY_BETWEEN_MESSAGES_MS);
        }
        log.info("Announced {} events", notifications.size());
    }
}
