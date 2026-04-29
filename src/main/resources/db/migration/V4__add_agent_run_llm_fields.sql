ALTER TABLE agent_runs
    ADD COLUMN model VARCHAR(100),
    ADD COLUMN prompt_version VARCHAR(50),
    ADD COLUMN input_tokens INTEGER,
    ADD COLUMN output_tokens INTEGER,
    ADD COLUMN latency_ms BIGINT;
