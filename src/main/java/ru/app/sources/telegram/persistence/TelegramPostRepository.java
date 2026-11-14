package ru.app.sources.telegram.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TelegramPostRepository extends JpaRepository<TelegramPostEntity, Long> {

    Optional<TelegramPostEntity> findByChannelAndPostId(String channel, String postId);
}
