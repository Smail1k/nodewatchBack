-- Некорректная дата остановит миграцию без удаления истории; null остаётся для диагностики.
ALTER TABLE alert ADD COLUMN recovered_at timestamptz;
UPDATE alert SET recovered_at = (payload->>'recoveredAt')::timestamptz
WHERE state = 'RECOVERED' AND payload->>'recoveredAt' IS NOT NULL;
CREATE INDEX alert_recovery_time ON alert(recovered_at) WHERE state = 'RECOVERED';
