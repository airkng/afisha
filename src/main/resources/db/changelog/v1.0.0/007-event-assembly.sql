--liquibase formatted sql

--changeset claude:007-event-assembly
ALTER TABLE raw_item ADD COLUMN event_date_to DATE;

-- Venues are now keyed by a stable code from venues.yaml.
ALTER TABLE venue ADD COLUMN code VARCHAR(64);
UPDATE venue SET code = 'venue-' || id WHERE code IS NULL;
ALTER TABLE venue ALTER COLUMN code SET NOT NULL;
ALTER TABLE venue ADD CONSTRAINT uq_venue_code UNIQUE (code);

ALTER TABLE event ADD COLUMN notified_at TIMESTAMP WITH TIME ZONE;
