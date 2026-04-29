ALTER TABLE idea_feedbacks
    ADD COLUMN processing_status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    ADD COLUMN retry_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN last_error TEXT,
    ADD COLUMN processed_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX idx_idea_feedbacks_processing_status ON idea_feedbacks(processing_status);
