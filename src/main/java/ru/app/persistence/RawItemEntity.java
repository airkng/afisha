package ru.app.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ru.app.persistence.enums.ClassifiedBy;
import ru.app.persistence.enums.RawItemStatus;

import java.time.Instant;
import java.time.LocalDate;

/**
 * The raw layer: one item exactly as a source published it — a Telegram
 * post or a row of a site listing. Canonical events are built on top of
 * these (see {@link EventEntity} and {@link EventMentionEntity}).
 * <p>
 * {@code (source, externalId)} is the dedup key. For Telegram the
 * externalId is the post's {@code data-post} value ("channel/123"), which
 * stays the same when the post is edited. {@code contentHash} is NOT the
 * dedup key: it only tells whether an already-known item changed since it
 * was last saved.
 * <p>
 * {@code publishedAt} is empty for site rows, which have no publish time.
 */
@Entity
@Table(name = "raw_item", uniqueConstraints = @UniqueConstraint(columnNames = {"source_id", "external_id"}))
@Getter
@Setter
@NoArgsConstructor
public class RawItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_id", nullable = false)
    private SourceEntity source;

    @Column(name = "external_id", nullable = false)
    private String externalId;

    @Column(length = 512)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String text;

    @Column(nullable = false, length = 512)
    private String url;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "event_date")
    private LocalDate eventDate;

    /** The last day when the item names a run of days; empty for a one-day event. */
    @Column(name = "event_date_to")
    private LocalDate eventDateTo;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RawItemStatus status = RawItemStatus.UNKNOWN;

    @Enumerated(EnumType.STRING)
    @Column(name = "classified_by", length = 16)
    private ClassifiedBy classifiedBy;

    /** The rule score behind {@code status}; empty when the source kind alone decided it. */
    @Column(name = "event_score")
    private Integer eventScore;

    /** Comma-separated names of the signals that fired, e.g. "event-date,time,format". */
    @Column(name = "event_signals", length = 512)
    private String eventSignals;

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
