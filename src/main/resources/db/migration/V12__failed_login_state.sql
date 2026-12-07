-- Окно, watermark и cooldown сохраняются атомарно вместе с audit_event и EVENT.
CREATE TABLE failed_login_state (
    rule_id uuid NOT NULL,
    object_id varchar(255) NOT NULL,
    processed_at timestamptz,
    raised_at timestamptz,
    window_seconds integer,
    attempt_count integer,
    attempts jsonb NOT NULL DEFAULT '[]'::jsonb CHECK (jsonb_typeof(attempts) = 'array'),
    PRIMARY KEY (rule_id, object_id)
);
