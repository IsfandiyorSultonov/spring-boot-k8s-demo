-- Scratch table for the @Transactional interview-prep sandbox (uz.learn.k8s.demo.transactional).
-- Safe to drop this table and this migration if the demo package is removed.
CREATE TABLE demo_accounts
(
    id         UUID                        NOT NULL,
    label      VARCHAR(100)                NOT NULL,
    owner_name VARCHAR(255)                NOT NULL,
    balance    NUMERIC(12, 2)              NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_demo_accounts PRIMARY KEY (id)
);

CREATE INDEX idx_demo_accounts_label_owner ON demo_accounts (label, owner_name);
