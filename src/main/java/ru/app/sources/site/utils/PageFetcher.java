package ru.app.sources.site.utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Downloads a web page as text. */
@Component
@RequiredArgsConstructor
@Slf4j
public class PageFetcher {

    private static final String USER_AGENT = "User-Agent";
    // Some sites serve a stub page to clients that do not look like a browser.
    private static final String USER_AGENT_VALUE = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36";
    private static final int HTTP_OK = 200;

    private final HttpClient httpClient;

    public String fetch(String url) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header(USER_AGENT, USER_AGENT_VALUE)
                .GET()
                .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Fetched {} — HTTP {}, {} chars", url, response.statusCode(), response.body().length());
            if (response.statusCode() != HTTP_OK) {
                throw new IllegalStateException("Unexpected HTTP %s for %s".formatted(response.statusCode(), url));
            }
            return response.body();
        } catch (IOException e) {
            throw new IllegalStateException("Could not fetch " + url, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while fetching " + url, e);
        }
    }
}
