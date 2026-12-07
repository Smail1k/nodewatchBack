-- Списки объектов и правила до настройки пусты; этот INSERT не перезаписывает существующие настройки.
INSERT INTO monitoring_settings (singleton_id, revision, configuration)
VALUES (1, 0, '{"revision":0,"metricIntervalSeconds":5,"serviceIntervalSeconds":10,
"metricRetentionDays":30,"eventRetentionDays":90,"alertRetentionDays":90,
"services":[],"files":[],"registryKeys":[],"rules":[]}'::jsonb)
ON CONFLICT (singleton_id) DO NOTHING;
