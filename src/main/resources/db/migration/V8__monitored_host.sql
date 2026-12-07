CREATE TABLE monitored_host (
    id smallint PRIMARY KEY CHECK (id = 1),
    hostname varchar(255) NOT NULL,
    observed_at timestamptz NOT NULL
);
