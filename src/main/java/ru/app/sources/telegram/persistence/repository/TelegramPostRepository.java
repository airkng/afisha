package ru.app.sources.telegram.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.app.sources.telegram.persistence.TelegramPostEntity;

import java.util.Optional;

public interface TelegramPostRepository extends JpaRepository<TelegramPostEntity, Long> {

    Optional<TelegramPostEntity> findByChannelAndPostId(String channel, String postId);
}
