-- UR InternLink schema

CREATE TABLE users (
    id                  BIGSERIAL PRIMARY KEY,
    email               VARCHAR(255) NOT NULL UNIQUE,
    password_hash       VARCHAR(255) NOT NULL,
    full_name           VARCHAR(160) NOT NULL,
    role                VARCHAR(20)  NOT NULL,
    enabled             BOOLEAN      NOT NULL DEFAULT TRUE,
    email_verified      BOOLEAN      NOT NULL DEFAULT FALSE,
    locale              VARCHAR(5)   NOT NULL DEFAULT 'en',
    email_notifications BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_login_at       TIMESTAMPTZ
);
CREATE INDEX idx_users_role ON users (role);

CREATE TABLE student_profiles (
    id             BIGSERIAL PRIMARY KEY,
    user_id        BIGINT       NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    student_number VARCHAR(9)   NOT NULL UNIQUE,
    phone          VARCHAR(20),
    gender         VARCHAR(20),
    date_of_birth  DATE,
    district       VARCHAR(40),
    department     VARCHAR(80),
    year_of_study  INTEGER,
    bio            TEXT,
    linkedin_url   VARCHAR(255),
    github_url     VARCHAR(255),
    cv_path        VARCHAR(255),
    cv_name        VARCHAR(255),
    cv_uploaded_at TIMESTAMPTZ,
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE student_skills (
    student_id BIGINT      NOT NULL REFERENCES student_profiles (id) ON DELETE CASCADE,
    skill      VARCHAR(60) NOT NULL,
    PRIMARY KEY (student_id, skill)
);

CREATE TABLE companies (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT       NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    name                VARCHAR(160) NOT NULL,
    description         TEXT,
    website             VARCHAR(255),
    industry            VARCHAR(80),
    district            VARCHAR(40),
    address             VARCHAR(255),
    phone               VARCHAR(20),
    registration_number VARCHAR(40),
    logo_path           VARCHAR(255),
    verification_status VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    verification_note   VARCHAR(500),
    verified_at         TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_companies_status ON companies (verification_status);

CREATE TABLE internships (
    id               BIGSERIAL PRIMARY KEY,
    company_id       BIGINT       NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    title            VARCHAR(160) NOT NULL,
    description      TEXT         NOT NULL,
    responsibilities TEXT,
    requirements     TEXT,
    district         VARCHAR(40)  NOT NULL,
    work_mode        VARCHAR(20)  NOT NULL DEFAULT 'ONSITE',
    duration_months  INTEGER      NOT NULL,
    paid             BOOLEAN      NOT NULL DEFAULT FALSE,
    stipend_rwf      INTEGER,
    slots            INTEGER      NOT NULL DEFAULT 1,
    deadline         DATE         NOT NULL,
    start_date       DATE,
    status           VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_internships_company ON internships (company_id);
CREATE INDEX idx_internships_status_deadline ON internships (status, deadline);

CREATE TABLE internship_skills (
    internship_id BIGINT      NOT NULL REFERENCES internships (id) ON DELETE CASCADE,
    skill         VARCHAR(60) NOT NULL,
    PRIMARY KEY (internship_id, skill)
);

CREATE TABLE list_items (
    id            BIGSERIAL PRIMARY KEY,
    student_id    BIGINT      NOT NULL REFERENCES student_profiles (id) ON DELETE CASCADE,
    internship_id BIGINT      NOT NULL REFERENCES internships (id) ON DELETE CASCADE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (student_id, internship_id)
);

CREATE TABLE bookmarks (
    id            BIGSERIAL PRIMARY KEY,
    student_id    BIGINT      NOT NULL REFERENCES student_profiles (id) ON DELETE CASCADE,
    internship_id BIGINT      NOT NULL REFERENCES internships (id) ON DELETE CASCADE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (student_id, internship_id)
);

CREATE TABLE applications (
    id                 BIGSERIAL PRIMARY KEY,
    student_id         BIGINT      NOT NULL REFERENCES student_profiles (id) ON DELETE CASCADE,
    internship_id      BIGINT      NOT NULL REFERENCES internships (id) ON DELETE CASCADE,
    status             VARCHAR(20) NOT NULL,
    previous_status    VARCHAR(20),
    cover_note         TEXT,
    shortlisted        BOOLEAN     NOT NULL DEFAULT FALSE,
    interview_at       TIMESTAMPTZ,
    interview_location VARCHAR(255),
    interview_note     TEXT,
    decision_note      TEXT,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (student_id, internship_id)
);
CREATE INDEX idx_applications_internship ON applications (internship_id);
CREATE INDEX idx_applications_status ON applications (status);

CREATE TABLE application_events (
    id             BIGSERIAL PRIMARY KEY,
    application_id BIGINT      NOT NULL REFERENCES applications (id) ON DELETE CASCADE,
    status         VARCHAR(20) NOT NULL,
    note           TEXT,
    actor_id       BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_events_application ON application_events (application_id);

CREATE TABLE messages (
    id             BIGSERIAL PRIMARY KEY,
    application_id BIGINT      NOT NULL REFERENCES applications (id) ON DELETE CASCADE,
    sender_id      BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    body           TEXT        NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    read_at        TIMESTAMPTZ
);
CREATE INDEX idx_messages_application ON messages (application_id, created_at);

CREATE TABLE notifications (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       VARCHAR(40)  NOT NULL,
    data       TEXT,
    link       VARCHAR(255),
    is_read    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_user ON notifications (user_id, created_at DESC);

CREATE TABLE announcements (
    id         BIGSERIAL PRIMARY KEY,
    title      VARCHAR(200) NOT NULL,
    body       TEXT,
    audience   VARCHAR(20)  NOT NULL DEFAULT 'ALL',
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_by BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at DATE
);

CREATE TABLE user_tokens (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token      VARCHAR(100) NOT NULL UNIQUE,
    type       VARCHAR(20)  NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL,
    used_at    TIMESTAMPTZ
);

CREATE TABLE audit_logs (
    id          BIGSERIAL PRIMARY KEY,
    actor_id    BIGINT REFERENCES users (id) ON DELETE SET NULL,
    action      VARCHAR(60) NOT NULL,
    target_type VARCHAR(40),
    target_id   BIGINT,
    details     TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_created ON audit_logs (created_at DESC);
