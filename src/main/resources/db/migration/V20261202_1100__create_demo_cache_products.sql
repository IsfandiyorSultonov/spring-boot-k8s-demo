-- Scratch table for the Hibernate caching interview-prep sandbox (uz.learn.k8s.demo.caching).
-- Safe to drop this table and this migration if the demo package is removed.
CREATE TABLE demo_cache_products
(
    id         UUID                        NOT NULL,
    name       VARCHAR(255)                NOT NULL,
    category   VARCHAR(100)                NOT NULL,
    price      NUMERIC(12, 2)              NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_demo_cache_products PRIMARY KEY (id)
);

CREATE INDEX idx_demo_cache_products_category ON demo_cache_products (category);
