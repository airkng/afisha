--liquibase formatted sql

--changeset claude:004-telegram-post-to-raw-item
ALTER TABLE telegram_post RENAME TO raw_item;
ALTER INDEX IF EXISTS telegram_post_pkey RENAME TO raw_item_pkey;
ALTER SEQUENCE IF EXISTS telegram_post_id_seq RENAME TO raw_item_id_seq;

ALTER TABLE raw_item ADD COLUMN source_id BIGINT;

-- Posts of a channel that is no longer in the seed list keep their rows:
-- the channel becomes a disabled source instead of losing its history.
INSERT INTO source (code, name, transport, kind, url, enabled)
SELECT DISTINCT r.channel, r.channel, 'TELEGRAM', 'MIXED_FEED', 'https://t.me/' || r.channel, FALSE
FROM raw_item r
WHERE NOT EXISTS (
    SELECT 1 FROM source s WHERE s.transport = 'TELEGRAM' AND s.code = r.channel
);

UPDATE raw_item r
SET source_id = s.id
FROM source s
WHERE s.transport = 'TELEGRAM' AND s.code = r.channel;

ALTER TABLE raw_item ALTER COLUMN source_id SET NOT NULL;
ALTER TABLE raw_item ADD CONSTRAINT fk_raw_item_source FOREIGN KEY (source_id) REFERENCES source (id);

ALTER TABLE raw_item DROP CONSTRAINT uq_telegram_post_channel_post_id;
ALTER TABLE raw_item DROP COLUMN channel;
ALTER TABLE raw_item RENAME COLUMN post_id TO external_id;
ALTER TABLE raw_item ADD CONSTRAINT uq_raw_item_source_external_id UNIQUE (source_id, external_id);

-- Rows parsed from a site listing have no publish time of their own.
ALTER TABLE raw_item ALTER COLUMN published_at DROP NOT NULL;

ALTER TABLE raw_item ADD COLUMN title VARCHAR(512);
ALTER TABLE raw_item ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'UNKNOWN';
ALTER TABLE raw_item ADD COLUMN classified_by VARCHAR(16);
ALTER TABLE raw_item ADD CONSTRAINT chk_raw_item_status CHECK (status IN ('EVENT', 'NOT_EVENT', 'UNKNOWN'));
ALTER TABLE raw_item ADD CONSTRAINT chk_raw_item_classified_by CHECK (classified_by IN ('RULES', 'LLM'));
