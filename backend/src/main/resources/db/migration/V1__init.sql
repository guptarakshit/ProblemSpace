-- ProblemSpace: initial schema (Flyway migration, PostgreSQL 16)
-- Core loop only: report -> confirm -> propose a fix -> verify -> resolved / reopened.

CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         TEXT        NOT NULL,
    username      TEXT        NOT NULL CHECK (username ~ '^[A-Za-z0-9_]{3,30}$'),
    password_hash TEXT        NOT NULL,
    role          TEXT        NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'MODERATOR')),
    disabled_at   TIMESTAMPTZ,                       -- accounts are disabled, never deleted
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- Case-insensitive uniqueness: Adi@x.com and adi@x.com are the same account.
CREATE UNIQUE INDEX users_email_key    ON users (lower(email));
CREATE UNIQUE INDEX users_username_key ON users (lower(username));

CREATE TABLE categories (
    id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    slug TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL
);

CREATE TABLE problems (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    reporter_id       BIGINT      NOT NULL REFERENCES users (id),
    category_id       BIGINT      NOT NULL REFERENCES categories (id),
    title             TEXT        NOT NULL CHECK (length(btrim(title)) BETWEEN 5 AND 150),
    description       TEXT        NOT NULL CHECK (length(btrim(description)) BETWEEN 1 AND 10000),
    location          TEXT        CHECK (length(location) <= 150),
    status            TEXT        NOT NULL DEFAULT 'OPEN'
                                  CHECK (status IN ('OPEN', 'VERIFYING', 'RESOLVED')),
    resolved_round_id BIGINT,                        -- the round that proved the fix; FK added below
    hidden_at         TIMESTAMPTZ,                   -- set by a moderator
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    search            TSVECTOR GENERATED ALWAYS AS (
                          setweight(to_tsvector('english', title), 'A') ||
                          setweight(to_tsvector('english', description), 'B')
                      ) STORED,
    -- A problem is RESOLVED if and only if it points at the round that proved it.
    CONSTRAINT problems_resolved_has_proof
        CHECK ((status = 'RESOLVED') = (resolved_round_id IS NOT NULL))
);
CREATE INDEX problems_search_idx   ON problems USING GIN (search);
CREATE INDEX problems_list_idx     ON problems (status, created_at DESC) WHERE hidden_at IS NULL;
CREATE INDEX problems_category_idx ON problems (category_id, created_at DESC) WHERE hidden_at IS NULL;
CREATE INDEX problems_reporter_idx ON problems (reporter_id);

-- "I have this too". The reporter gets a row as well, created with the problem.
CREATE TABLE confirmations (
    problem_id BIGINT      NOT NULL REFERENCES problems (id),
    user_id    BIGINT      NOT NULL REFERENCES users (id),
    note       TEXT        CHECK (length(note) <= 1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (problem_id, user_id)                -- one per person per problem
);
CREATE INDEX confirmations_user_idx ON confirmations (user_id);

CREATE TABLE solutions (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    problem_id  BIGINT      NOT NULL REFERENCES problems (id),
    author_id   BIGINT      NOT NULL REFERENCES users (id),
    title       TEXT        NOT NULL CHECK (length(btrim(title)) BETWEEN 5 AND 150),
    description TEXT        NOT NULL CHECK (length(btrim(description)) BETWEEN 1 AND 10000),
    link        TEXT        CHECK (link ~ '^https?://'),
    status      TEXT        NOT NULL DEFAULT 'PROPOSED'
                            CHECK (status IN ('PROPOSED', 'IN_PROGRESS', 'DELIVERED', 'WITHDRAWN')),
    hidden_at   TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (id, problem_id)                          -- target for the composite FK below
);
CREATE INDEX solutions_problem_idx ON solutions (problem_id);
CREATE INDEX solutions_author_idx  ON solutions (author_id);

-- One attempt at proving that one solution fixed one problem.
CREATE TABLE verification_rounds (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    problem_id     BIGINT      NOT NULL REFERENCES problems (id),
    solution_id    BIGINT      NOT NULL,
    status         TEXT        NOT NULL DEFAULT 'OPEN'
                               CHECK (status IN ('OPEN', 'PASSED', 'FAILED', 'EXPIRED', 'OVERTURNED')),
    -- Frozen when the round opens, so the target cannot move during the vote.
    eligible_count INT         NOT NULL CHECK (eligible_count >= 1),
    quorum         INT         NOT NULL CHECK (quorum >= 1),
    opened_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    closes_at      TIMESTAMPTZ NOT NULL,
    closed_at      TIMESTAMPTZ,
    CHECK (quorum <= eligible_count),
    CHECK (closes_at > opened_at),
    CHECK ((status = 'OPEN') = (closed_at IS NULL)),
    UNIQUE (id, problem_id),
    -- The solution must belong to this same problem.
    FOREIGN KEY (solution_id, problem_id) REFERENCES solutions (id, problem_id)
);
-- At most one open round per problem, even if two requests race.
CREATE UNIQUE INDEX one_open_round_per_problem ON verification_rounds (problem_id) WHERE status = 'OPEN';
CREATE INDEX rounds_problem_idx  ON verification_rounds (problem_id, opened_at DESC);
CREATE INDEX rounds_solution_idx ON verification_rounds (solution_id);
CREATE INDEX rounds_deadline_idx ON verification_rounds (closes_at) WHERE status = 'OPEN';

ALTER TABLE problems ADD CONSTRAINT problems_resolved_round_fk
    FOREIGN KEY (resolved_round_id, id) REFERENCES verification_rounds (id, problem_id);

CREATE TABLE verification_votes (
    round_id   BIGINT      NOT NULL,
    user_id    BIGINT      NOT NULL,
    problem_id BIGINT      NOT NULL,                 -- repeated so the two FKs below can share it
    fixed      BOOLEAN     NOT NULL,
    comment    TEXT        CHECK (length(comment) <= 1000),
    voted_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (round_id, user_id),                 -- one vote per person per round
    CONSTRAINT objection_needs_reason CHECK (fixed OR length(btrim(coalesce(comment, ''))) > 0),
    FOREIGN KEY (round_id, problem_id) REFERENCES verification_rounds (id, problem_id),
    -- Only someone who said "I have this too" on this problem can vote.
    CONSTRAINT voter_is_affected
        FOREIGN KEY (problem_id, user_id) REFERENCES confirmations (problem_id, user_id)
);
CREATE INDEX votes_confirmation_idx ON verification_votes (problem_id, user_id);

-- "It's not fixed after all", filed against a round that passed.
CREATE TABLE disputes (
    round_id   BIGINT      NOT NULL,
    user_id    BIGINT      NOT NULL,
    problem_id BIGINT      NOT NULL,
    reason     TEXT        NOT NULL CHECK (length(btrim(reason)) BETWEEN 1 AND 1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (round_id, user_id),
    FOREIGN KEY (round_id, problem_id) REFERENCES verification_rounds (id, problem_id),
    CONSTRAINT disputer_is_affected
        FOREIGN KEY (problem_id, user_id) REFERENCES confirmations (problem_id, user_id)
);
CREATE INDEX disputes_confirmation_idx ON disputes (problem_id, user_id);

-- Append-only history. Drives the timeline on the problem page.
CREATE TABLE problem_events (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    problem_id  BIGINT      NOT NULL REFERENCES problems (id),
    actor_id    BIGINT      REFERENCES users (id),   -- NULL when the deadline job did it
    type        TEXT        NOT NULL CHECK (type IN (
                    'REPORTED', 'SOLUTION_PROPOSED', 'VERIFICATION_STARTED', 'VERIFICATION_PASSED',
                    'VERIFICATION_FAILED', 'VERIFICATION_EXPIRED', 'REOPENED', 'HIDDEN', 'UNHIDDEN')),
    solution_id BIGINT      REFERENCES solutions (id),
    round_id    BIGINT      REFERENCES verification_rounds (id),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX events_problem_idx ON problem_events (problem_id, id);

INSERT INTO categories (slug, name) VALUES
    ('campus', 'Campus'), ('transport', 'Transport'), ('housing', 'Housing'),
    ('technology', 'Technology'), ('public-services', 'Public services'), ('other', 'Other');
