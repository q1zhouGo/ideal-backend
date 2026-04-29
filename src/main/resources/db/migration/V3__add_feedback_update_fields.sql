ALTER TABLE idea_feedbacks
    ADD COLUMN user_id VARCHAR(100) NOT NULL DEFAULT 'default';

ALTER TABLE idea_histories
    ADD COLUMN change_reason TEXT,
    ADD COLUMN before_snapshot_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    ADD COLUMN after_snapshot_json JSONB NOT NULL DEFAULT '{}'::jsonb;

CREATE INDEX idx_idea_feedbacks_user_id ON idea_feedbacks(user_id);
