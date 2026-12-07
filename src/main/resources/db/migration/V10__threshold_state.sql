-- История не удаляется. Некорректная старая ACTIVE-запись требует явного исправления перед миграцией.
ALTER TABLE alert ADD COLUMN rule_id uuid;
ALTER TABLE alert ADD COLUMN object_id varchar(255);
ALTER TABLE alert ADD COLUMN kind varchar(255);
UPDATE alert SET rule_id = (payload->>'ruleId')::uuid,
    object_id = payload->>'objectId', kind = payload->>'kind';
ALTER TABLE alert ADD CONSTRAINT active_threshold_has_target
    CHECK (state <> 'ACTIVE' OR (rule_id IS NOT NULL AND object_id IS NOT NULL AND kind IS NOT NULL AND kind = 'THRESHOLD'));
CREATE UNIQUE INDEX alert_one_active ON alert(rule_id, object_id) WHERE state = 'ACTIVE';
CREATE TABLE threshold_state (
    rule_id uuid NOT NULL,
    object_id varchar(255) NOT NULL,
    last_processed_at timestamptz,
    previous_valid_at timestamptz,
    above_since timestamptz,
    active boolean NOT NULL DEFAULT false,
    threshold double precision,
    duration_seconds integer,
    PRIMARY KEY(rule_id, object_id)
);
