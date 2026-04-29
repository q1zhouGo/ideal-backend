ALTER TABLE ideas
    ADD COLUMN user_id VARCHAR(100) NOT NULL DEFAULT 'default',
    ADD COLUMN raw_input TEXT NOT NULL DEFAULT '',
    ADD COLUMN completion_score INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN clarifying_questions_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN next_step_json JSONB NOT NULL DEFAULT '{}'::jsonb;

CREATE INDEX idx_ideas_user_id_updated_at ON ideas(user_id, updated_at DESC);
