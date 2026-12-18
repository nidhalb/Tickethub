CREATE TABLE teams (
    id          BIGSERIAL    PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    description TEXT,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    deleted_at  TIMESTAMPTZ
);

CREATE UNIQUE INDEX ux_teams_name_active
    ON teams (lower(name))
    WHERE deleted_at IS NULL;

CREATE TABLE users (
    id            BIGSERIAL    PRIMARY KEY,
    keycloak_id   VARCHAR(36)  NOT NULL UNIQUE,
    name          VARCHAR(150) NOT NULL,
    email         VARCHAR(255) NOT NULL,
    team_id       BIGINT       REFERENCES teams (id),
    app_role      VARCHAR(20)  NOT NULL
                  CHECK (app_role IN ('SUPER_USER', 'TEAM_ADMIN', 'AGENT')),
    business_role VARCHAR(20)
                  CHECK (business_role IN ('TECHNICIAN', 'SUPPORT', 'ANALYST')),
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    deleted_at    TIMESTAMPTZ,

    CONSTRAINT ck_users_team_required
        CHECK (app_role = 'SUPER_USER' OR team_id IS NOT NULL)
);

CREATE UNIQUE INDEX ux_users_email_active
    ON users (lower(email))
    WHERE deleted_at IS NULL;

CREATE INDEX ix_users_team ON users (team_id);

ALTER TABLE teams
    ADD COLUMN team_admin_id BIGINT REFERENCES users (id);

CREATE TABLE tickets (
    id          BIGSERIAL    PRIMARY KEY,
    title       VARCHAR(120) NOT NULL CHECK (length(trim(title)) > 0),
    description TEXT         NOT NULL CHECK (length(trim(description)) > 0),
    status      VARCHAR(20)  NOT NULL DEFAULT 'OPEN'
                CHECK (status IN ('OPEN', 'IN_PROGRESS', 'DONE')),
    priority    VARCHAR(20)  NOT NULL DEFAULT 'NORMAL'
                CHECK (priority IN ('LOW', 'NORMAL', 'HIGH', 'CRITICAL')),
    creator_id  BIGINT       NOT NULL REFERENCES users (id),
    assignee_id BIGINT       REFERENCES users (id),
    team_id     BIGINT       NOT NULL REFERENCES teams (id),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    deleted_at  TIMESTAMPTZ,
    version     BIGINT       NOT NULL DEFAULT 0,

    CONSTRAINT ck_tickets_assignee_when_started
        CHECK (status = 'OPEN' OR assignee_id IS NOT NULL)
);

CREATE INDEX ix_tickets_team_active ON tickets (team_id) WHERE deleted_at IS NULL;
CREATE INDEX ix_tickets_assignee    ON tickets (assignee_id);
CREATE INDEX ix_tickets_status      ON tickets (status);