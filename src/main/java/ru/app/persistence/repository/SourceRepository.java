package ru.app.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.app.persistence.SourceEntity;
import ru.app.persistence.enums.SourceTransport;

import java.util.List;

public interface SourceRepository extends JpaRepository<SourceEntity, Long> {

    List<SourceEntity> findByTransportAndEnabledTrueOrderByCode(SourceTransport transport);
}
