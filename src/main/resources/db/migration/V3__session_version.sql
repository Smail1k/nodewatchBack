-- Версия обеспечивает распознавание новых записей и оптимистическую блокировку Spring Data JDBC.
ALTER TABLE administrator_session ADD COLUMN version bigint NOT NULL DEFAULT 0;
