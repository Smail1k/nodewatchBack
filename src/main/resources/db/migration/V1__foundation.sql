-- Администратор и пароль по умолчанию не создаются; настройка появится на этапе аутентификации.
CREATE TABLE administrator (
    singleton_id smallint PRIMARY KEY CHECK (singleton_id = 1),
    login varchar(128) NOT NULL UNIQUE CHECK (length(trim(login)) > 0),
    password_hash text NOT NULL CHECK (length(password_hash) > 0),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE monitoring_settings (
    singleton_id smallint PRIMARY KEY CHECK (singleton_id = 1),
    revision bigint NOT NULL DEFAULT 0 CHECK (revision >= 0),
    configuration jsonb NOT NULL CHECK (jsonb_typeof(configuration) = 'object'),
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Схема истории, правил и сессий появится после согласования контракта.
