package ru.app.sources.telegram.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/**
 * One persisted Telegram post. {@code (channel, postId)} is the real dedup
 * key — it's stable across edits (see {@link ru.app.sources.telegram.dto.TelegramPost}).
 * {@code contentHash} is NOT the dedup key; it only tells
 * {@link ru.app.sources.telegram.TelegramPostIngestService} whether an
 * already-known post's text changed since it was last saved, so an edited
 * post gets its eventDate/text refreshed instead of being silently ignored.
 */
@Entity
@Table(name = "telegram_post", uniqueConstraints = @UniqueConstraint(columnNames = {"channel", "post_id"}))
@Getter
@Setter
@NoArgsConstructor
public class TelegramPostEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String channel;

    @Column(name = "post_id", nullable = false)
    private String postId;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String text;

    @Column(name = "published_at", nullable = false)
    private Instant publishedAt;

    @Column(name = "event_date")
    private LocalDate eventDate;

    @Column(nullable = false, length = 512)
    private String url;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
