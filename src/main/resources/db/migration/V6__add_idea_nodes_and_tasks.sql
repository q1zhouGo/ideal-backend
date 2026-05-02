CREATE TABLE idea_nodes (
    id BIGSERIAL PRIMARY KEY,
    idea_id BIGINT NOT NULL REFERENCES ideas(id),
    title VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(64) NOT NULL,
    completion_criteria TEXT,
    order_index INTEGER DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE
);

CREATE TABLE idea_node_tasks (
    id BIGSERIAL PRIMARY KEY,
    idea_id BIGINT NOT NULL REFERENCES ideas(id),
    node_id BIGINT NOT NULL REFERENCES idea_nodes(id),
    title VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(64) NOT NULL,
    order_index INTEGER DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE
);

ALTER TABLE idea_feedbacks
    ADD COLUMN source VARCHAR(64) NOT NULL DEFAULT 'NATURAL_FEEDBACK';

CREATE INDEX idx_idea_nodes_idea_status ON idea_nodes(idea_id, status);
CREATE INDEX idx_idea_node_tasks_node_status ON idea_node_tasks(node_id, status);
CREATE INDEX idx_idea_feedbacks_idea_created_at ON idea_feedbacks(idea_id, created_at DESC);
