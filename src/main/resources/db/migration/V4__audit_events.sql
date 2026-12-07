-- Сохраняется полное нормализованное событие; ID неизменен при повторной доставке.
CREATE TABLE audit_event (
    id uuid PRIMARY KEY,
    occurred_at timestamptz NOT NULL,
    payload jsonb NOT NULL CHECK (jsonb_typeof(payload) = 'object')
);
CREATE INDEX audit_event_time ON audit_event (occurred_at, id);
