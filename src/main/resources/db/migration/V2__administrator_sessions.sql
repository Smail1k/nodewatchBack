-- Исходный bearer-токен не сохраняется; сессия принадлежит единственному администратору.
CREATE TABLE administrator_session (
    token_hash varchar(64) PRIMARY KEY CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    administrator_id smallint NOT NULL DEFAULT 1 REFERENCES administrator(singleton_id),
    issued_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL CHECK (expires_at > issued_at),
    revoked_at timestamptz
);

CREATE INDEX administrator_session_expiry ON administrator_session(expires_at);
