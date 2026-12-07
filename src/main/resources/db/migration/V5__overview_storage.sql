-- Обзор читает реальные записи; отсутствие измерения не заменяется нулевым образцом.
CREATE TABLE metric_sample (
    id uuid PRIMARY KEY,
    measured_at timestamptz NOT NULL,
    payload jsonb NOT NULL CHECK (jsonb_typeof(payload) = 'object')
);
CREATE INDEX metric_sample_time ON metric_sample(measured_at, id);

CREATE TABLE service_observation (
    name varchar(255) PRIMARY KEY,
    display_name varchar(255),
    measured_at timestamptz,
    state varchar(255) NOT NULL CHECK (state IN ('RUNNING','STOPPED','START_PENDING',
        'STOP_PENDING','PAUSED','PAUSE_PENDING','CONTINUE_PENDING','UNKNOWN'))
);

CREATE TABLE alert (
    id uuid PRIMARY KEY,
    state varchar(255) NOT NULL CHECK (state IN ('ACTIVE','RECOVERED','EVENT')),
    payload jsonb NOT NULL CHECK (jsonb_typeof(payload) = 'object')
);
CREATE INDEX alert_state ON alert(state);
