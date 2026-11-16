package ru.app.classification;

import org.junit.jupiter.api.Test;
import ru.app.classification.dto.EventScore;
import ru.app.classification.service.EventScorer;
import ru.app.persistence.enums.RawItemStatus;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the production rules over 100 real posts labelled by hand
 * ({@code classification/labelled-posts.csv}: id, text, event_date, status)
 * and fails if quality drops below what the rules had when they were
 * last calibrated (precision 93%, recall 90%). Run it after every edit of
 * {@code event-scoring.yaml}; it prints each disagreement with the signals
 * that led to it.
 * <p>
 * What the numbers mean: precision — of the posts the rules call an event,
 * how many were labelled an event; recall — of the posts labelled an
 * event, how many the rules call an event. A post left in the grey zone
 * counts against recall but not against precision.
 * <p>
 * Limits of this sample: the rules were tuned on these very posts, so on
 * new posts they do somewhat worse, and a few labels are debatable (a
 * weather warning marked as an event). Treat the thresholds below as a
 * tripwire, not as a measurement of real quality.
 */
class EventScorerLabelledSampleTest {

    private static final double MIN_PRECISION = 0.90;
    private static final double MIN_RECALL = 0.85;

    private final EventScorer scorer = new EventScorer(ScoringTestSupport.productionRules());

    @Test
    void rulesKeepTheirQualityOnTheLabelledSample() {
        List<String[]> rows = readCsv("/classification/labelled-posts.csv");
        // header: id, text, event_date, status
        List<String[]> posts = rows.subList(1, rows.size());

        int labelledEvents = 0;
        int predictedEvents = 0;
        int correctEvents = 0;
        int greyZone = 0;

        for (String[] post : posts) {
            String id = post[0];
            String text = post[1];
            boolean hasEventDate = !post[2].isBlank();
            RawItemStatus label = RawItemStatus.valueOf(post[3].trim());

            EventScore score = scorer.score(text, hasEventDate);

            if (label == RawItemStatus.EVENT) {
                labelledEvents++;
            }
            if (score.status() == RawItemStatus.EVENT) {
                predictedEvents++;
                if (label == RawItemStatus.EVENT) {
                    correctEvents++;
                }
            }
            if (score.status() == RawItemStatus.UNKNOWN) {
                greyZone++;
            }
            if (score.status() != label) {
                System.out.printf("[%s] labelled %s, rules say %s (score %d, %s): %s%n",
                        id, label, score.status(), score.score(), score.signals(),
                        text.length() > 100 ? text.substring(0, 100) + "…" : text);
            }
        }

        double precision = (double) correctEvents / predictedEvents;
        double recall = (double) correctEvents / labelledEvents;
        System.out.printf("%d posts: precision %.0f%%, recall %.0f%%, grey zone %d%n",
                posts.size(), precision * 100, recall * 100, greyZone);

        assertThat(posts).hasSize(100);
        assertThat(precision).as("precision").isGreaterThanOrEqualTo(MIN_PRECISION);
        assertThat(recall).as("recall").isGreaterThanOrEqualTo(MIN_RECALL);
    }

    /** A minimal RFC 4180 reader: quoted fields, doubled quotes, commas and line breaks inside quotes. */
    private static List<String[]> readCsv(String classpathResource) {
        String content;
        try (InputStream in = EventScorerLabelledSampleTest.class.getResourceAsStream(classpathResource)) {
            if (in == null) {
                throw new IllegalStateException(classpathResource + " is not on the classpath");
            }
            content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (content.startsWith("﻿")) {
            content = content.substring(1);
        }

        List<String[]> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;

        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < content.length() && content.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (c == '\n') {
                row.add(field.toString());
                field.setLength(0);
                rows.add(row.toArray(new String[0]));
                row = new ArrayList<>();
            } else if (c != '\r') {
                field.append(c);
            }
        }
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            rows.add(row.toArray(new String[0]));
        }
        return rows;
    }
}
