package ru.app.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** A place where events happen. Known spellings of its name live in {@link VenueAliasEntity}. */
@Entity
@Table(name = "venue")
@Getter
@Setter
@NoArgsConstructor
public class VenueEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Stable key of the venue in {@code venues.yaml}; a venue can be renamed without changing it. */
    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(length = 512)
    private String address;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }
}
