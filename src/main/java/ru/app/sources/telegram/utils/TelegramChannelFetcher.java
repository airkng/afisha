package ru.app.sources.telegram.utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import ru.app.config.TelegramProperties;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static ru.app.config.TelegramProperties.USER_AGENT_VALUE;

/**
 * Downloads the static HTML preview of a public Telegram channel
 * ({@code https://t.me/s/<channel>}). No bot token or auth needed — this
 * is the same page Telegram serves to search engines and unauthenticated
 * browsers.
 * <p>
 * Important: this is a fixed-size page of the channel's most recent posts
 * (around the last ~20), not a date-bounded window — it is NOT "the last
 * week" or any other time range. Telegram paginates further history via
 * a {@code ?before=<post-id>} query param, which this class does not walk
 * yet. Once dedup-by-post-id exists in the database, fetching should keep
 * walking {@code ?before=} pages until it hits a post already seen,
 * rather than always reading just this first page.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TelegramChannelFetcher {
    private static final String POST_CHANNEL_PATH = "s/";
    private static final String USER_AGENT = "User-Agent";

    private final HttpClient httpClient;
    private final TelegramProperties telegramProperties;

    /**
     * @param channel channel username without '@', e.g. {@code "surfcoffeekzn"}
     * @return raw HTML of the channel's preview page
     */
    public String fetchHtml(String channel) {
        HttpRequest request = createHttpRequest(channel);

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            log.info("Fetched channel {} — HTTP {}, {} bytes", channel, response.statusCode(), response.body().length());

            if (response.statusCode() != HttpStatus.OK.value()) {
                throw new IllegalStateException("Unexpected HTTP %s for channel %s".formatted(response.statusCode(), channel));
            }

            return response.body();

        } catch (IOException | InterruptedException e) {

            log.error("Failed to fetch channel {}", channel, e);

            throw new IllegalStateException("Could not fetch Telegram channel %s".formatted(channel), e);
        }
    }

    private HttpRequest createHttpRequest(String channel) {
        return HttpRequest.newBuilder()
                .uri(URI.create(telegramProperties.getUrl() + POST_CHANNEL_PATH + channel))
                .timeout(Duration.ofSeconds(15))
                // t.me serves a stripped-down/empty page to clients without a browser-like UA.
                .header(USER_AGENT, USER_AGENT_VALUE)
                .GET()
                .build();
    }
}
