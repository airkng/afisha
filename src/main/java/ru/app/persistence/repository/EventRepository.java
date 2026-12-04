package ru.app.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.app.persistence.EventEntity;

import java.time.LocalDate;
import java.util.List;

public interface EventRepository extends JpaRepository<EventEntity, Long> {

    /** Events that take place on at least one day of the given span. A one-day event spans its single day. */
    @Query("select e from EventEntity e left join fetch e.venue "
            + "where e.dateFrom <= :lastDay and coalesce(e.dateTo, e.dateFrom) >= :firstDay "
            + "order by e.id")
    List<EventEntity> findOverlapping(@Param("firstDay") LocalDate firstDay, @Param("lastDay") LocalDate lastDay);

    /** Events not announced yet that take place on at least one day from today to lastDay, soonest first. */
    @Query("select e from EventEntity e left join fetch e.venue "
            + "where e.notifiedAt is null and coalesce(e.dateTo, e.dateFrom) >= :today and e.dateFrom <= :lastDay "
            + "order by e.dateFrom, e.startTime, e.id")
    List<EventEntity> findPendingNotification(@Param("today") LocalDate today, @Param("lastDay") LocalDate lastDay);
}
