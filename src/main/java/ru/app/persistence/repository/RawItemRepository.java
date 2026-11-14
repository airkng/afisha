package ru.app.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.app.persistence.RawItemEntity;

import java.util.Optional;

public interface RawItemRepository extends JpaRepository<RawItemEntity, Long> {

    Optional<RawItemEntity> findBySourceIdAndExternalId(Long sourceId, String externalId);
}
