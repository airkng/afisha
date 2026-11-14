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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ru.app.persistence.enums.SourceKind;
import ru.app.persistence.enums.SourceTransport;

import java.time.Instant;

/**
 * Something the aggregator reads: a Telegram channel or a site.
 * <p>
 * {@code code} is unique within a transport. For {@link SourceTransport#TELEGRAM}
 * it is the channel username without '@' — exactly what the fetcher puts
 * into {@code t.me/s/<code>}. {@code url} is the public link to the source.
 * <p>
 * {@code lastFetchHash} is for site pages (skip parsing when the page did
 * not change). Telegram channels leave it empty: their page changes on
 * every request because of view counters.
 */
@Entity
@Table(name = "source", uniqueConstraints = @UniqueConstraint(columnNames = {"transport", "code"}))
@Getter
@Setter
@NoArgsConstructor
public class SourceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String code;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SourceTransport transport;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SourceKind kind;

    @Column(nullable = false, length = 512)
    private String url;

    /** The venue to assume when a post does not name one (a coffee shop's own channel). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "default_venue_id")
    private VenueEntity defaultVenue;

    @Column(name = "default_category", length = 64)
    private String defaultCategory;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "last_fetch_hash", length = 64)
    private String lastFetchHash;

    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }
}
