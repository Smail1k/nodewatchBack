-- Время вынесено из JSONB для индексированного периода и однозначной сортировки.
ALTER TABLE alert ADD COLUMN raised_at timestamptz;
UPDATE alert SET raised_at = (payload->>'raisedAt')::timestamptz;
ALTER TABLE alert ALTER COLUMN raised_at SET NOT NULL;
CREATE INDEX alert_time ON alert(raised_at, id);
