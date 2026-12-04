--liquibase formatted sql

--changeset claude:008-kachalov-source
INSERT INTO source (code, name, transport, kind, url) VALUES
    ('kachalov', 'Театр им. Качалова', 'SITE', 'AFISHA', 'https://teatrkachalov.ru/affiche/base/');
