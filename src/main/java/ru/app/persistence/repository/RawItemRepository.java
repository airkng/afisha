package ru.app.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.app.persistence.RawItemEntity;
import ru.app.persistence.enums.ClassifiedBy;

import java.util.List;
import java.util.Optional;

public interface RawItemRepository extends JpaRepository<RawItemEntity, Long> {

    Optional<RawItemEntity> findBySourceIdAndExternalId(Long sourceId, String externalId);

    /** Every item not classified by the given party (never-classified ones included), with its source loaded. */
    @Query("select r from RawItemEntity r join fetch r.source "
            + "where r.classifiedBy is null or r.classifiedBy <> :classifiedBy")
    List<RawItemEntity> findAllNotClassifiedBy(@Param("classifiedBy") ClassifiedBy classifiedBy);
}
