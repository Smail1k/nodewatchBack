-- Общая блокировка capture_state сериализует checkpoint и ограничение ёмкости всех каналов.
CREATE TABLE audit_capture_state (
    id smallint PRIMARY KEY CHECK(id=1),
    revision bigint NOT NULL DEFAULT 0,
    checkpoints jsonb NOT NULL DEFAULT '{}'::jsonb CHECK(jsonb_typeof(checkpoints)='object')
);
INSERT INTO audit_capture_state(id) VALUES(1);
CREATE TABLE audit_outbox (
    id uuid PRIMARY KEY,
    delivery_order bigserial NOT NULL UNIQUE,
    envelope text NOT NULL,
    created_at timestamptz NOT NULL
);
