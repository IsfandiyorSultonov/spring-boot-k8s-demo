CREATE TABLE deleted_users
(
    id         UUID                        NOT NULL,
    name       VARCHAR(255)                NOT NULL,
    email      VARCHAR(255)                NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    deleted_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_deleted_users PRIMARY KEY (id)
);
