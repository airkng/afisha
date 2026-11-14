--liquibase formatted sql

--changeset claude:006-raw-item-event-score
ALTER TABLE raw_item ADD COLUMN event_score INTEGER;
ALTER TABLE raw_item ADD COLUMN event_signals VARCHAR(512);
