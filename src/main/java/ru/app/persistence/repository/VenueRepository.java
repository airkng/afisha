package ru.app.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.app.persistence.VenueEntity;

import java.util.Optional;

public interface VenueRepository extends JpaRepository<VenueEntity, Long> {

    Optional<VenueEntity> findByCode(String code);
}
