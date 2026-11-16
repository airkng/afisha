package ru.app.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.app.persistence.VenueAliasEntity;

public interface VenueAliasRepository extends JpaRepository<VenueAliasEntity, Long> {
}
