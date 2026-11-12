package ru.app.sources.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Downloads the static HTML preview of a public Telegram channel
 * ({@code https://t.me/s/<channel>}). No bot token or auth needed — this
 * is the same page Telegram serves to search engines and unauthenticated
 * browsers.
 */
@Component
public class TelegramChannelFetcher {

    private static final Logger log = LoggerFactory.getLogger(TelegramChannelFetcher.class);
    private static final String BASE_URL = "https://t.me/s/";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /**
     * @param channel channel username without '@', e.g. {@code "surfcoffeekzn"}
     * @return raw HTML of the channel's preview page
     */
    public String fetchHtml(String channel) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + channel))
                .timeout(Duration.ofSeconds(15))
                // t.me serves a stripped-down/empty page to clients without a browser-like UA.
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .GET()
                .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Fetched channel {} — HTTP {}, {} bytes", channel, response.statusCode(), response.body().length());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Unexpected HTTP " + response.statusCode() + " for channel " + channel);
            }
            return response.body();
        } catch (IOException | InterruptedException e) {
            log.error("Failed to fetch channel {}", channel, e);
            throw new IllegalStateException("Could not fetch Telegram channel " + channel, e);
        }
    }
}
