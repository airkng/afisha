package ru.app.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.app.persistence.RawItemEntity;
import ru.app.persistence.enums.ClassifiedBy;
import ru.app.persistence.enums.RawItemStatus;

import java.util.List;
import java.util.Optional;

public interface RawItemRepository extends JpaRepository<RawItemEntity, Long> {

    Optional<RawItemEntity> findBySourceIdAndExternalId(Long sourceId, String externalId);

    /** Every item not classified by the given party (never-classified ones included), with its source loaded. */
    @Query("select r from RawItemEntity r join fetch r.source "
            + "where r.classifiedBy is null or r.classifiedBy <> :classifiedBy")
    List<RawItemEntity> findAllNotClassifiedBy(@Param("classifiedBy") ClassifiedBy classifiedBy);

    /**
     * Items with the given status and an event date that no event mentions yet, oldest first,
     * with the source and its default venue loaded.
     */
    @Query("select r from RawItemEntity r join fetch r.source s left join fetch s.defaultVenue "
            + "where r.status = :status and r.eventDate is not null "
            + "and not exists (select m.id from EventMentionEntity m where m.rawItem = r) "
            + "order by r.publishedAt, r.id")
    List<RawItemEntity> findWithStatusAndDateButNoEvent(@Param("status") RawItemStatus status);
}
