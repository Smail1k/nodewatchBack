-- Только нетронутая начальная конфигурация. Пользовательские настройки не сбрасываются.
UPDATE monitoring_settings SET revision = 1,
configuration = jsonb_set(jsonb_set(configuration, '{revision}', '1'::jsonb), '{rules}',
'[{"id":"334b475e-14a6-568f-b07a-d0261fd53ec4","kind":"CPU_HIGH","enabled":true,"severity":"WARNING","objectIds":[],"threshold":90,"durationSeconds":60,"windowSeconds":null,"count":null},{"id":"88d24822-d28b-5f00-90ce-e6a590561d4b","kind":"RAM_HIGH","enabled":true,"severity":"WARNING","objectIds":[],"threshold":90,"durationSeconds":60,"windowSeconds":null,"count":null},{"id":"e3faf91f-3887-5b83-af0c-251d9a18ea93","kind":"DISK_LOW","enabled":false,"severity":"WARNING","objectIds":[],"threshold":10,"durationSeconds":null,"windowSeconds":null,"count":null},{"id":"2cf5eb20-0813-59ae-b7c4-c8151e17c049","kind":"SERVICE_STOPPED","enabled":false,"severity":"WARNING","objectIds":[],"threshold":null,"durationSeconds":null,"windowSeconds":null,"count":null},{"id":"af76de00-7c29-56cb-ada7-9d7809ce1b76","kind":"FAILED_LOGINS","enabled":true,"severity":"WARNING","objectIds":[],"threshold":null,"durationSeconds":null,"windowSeconds":300,"count":5}]'::jsonb)
WHERE singleton_id = 1 AND revision = 0
AND configuration->'rules' = '[]'::jsonb AND configuration->'services' = '[]'::jsonb
AND configuration->'files' = '[]'::jsonb AND configuration->'registryKeys' = '[]'::jsonb;
