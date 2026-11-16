package ru.app.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.app.persistence.EventMentionEntity;

import java.util.List;

public interface EventMentionRepository extends JpaRepository<EventMentionEntity, Long> {

    @Query("select m from EventMentionEntity m join fetch m.rawItem where m.event.id = :eventId order by m.id")
    List<EventMentionEntity> findByEventIdWithRawItem(@Param("eventId") Long eventId);
}
