CREATE TABLE user_account (
    id UUID PRIMARY KEY,
    email VARCHAR(200) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    password_change_required BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE user_roles (
    user_id UUID NOT NULL,
    role VARCHAR(30) NOT NULL,
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES user_account(id) ON DELETE CASCADE
);

CREATE TABLE refresh_session (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    token_hash VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NOT NULL,
    revoked_at TIMESTAMP NULL,
    CONSTRAINT fk_refresh_session_user FOREIGN KEY (user_id) REFERENCES user_account(id) ON DELETE CASCADE
);

CREATE TABLE study_group (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE enrollment (
    id UUID PRIMARY KEY,
    external_code VARCHAR(80) NOT NULL UNIQUE,
    child_full_name VARCHAR(200) NOT NULL,
    parent_full_name VARCHAR(200) NOT NULL,
    phone VARCHAR(50),
    email VARCHAR(200),
    address VARCHAR(300),
    group_id UUID,
    status VARCHAR(30) NOT NULL DEFAULT 'NEW',
    priority_score INTEGER NOT NULL DEFAULT 0,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    has_medical_note BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT,
    CONSTRAINT fk_enrollment_group FOREIGN KEY (group_id) REFERENCES study_group(id)
);

CREATE TABLE enrollment_tag (
    id UUID PRIMARY KEY,
    enrollment_id UUID NOT NULL,
    name VARCHAR(80) NOT NULL,
    CONSTRAINT fk_tag_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollment(id) ON DELETE CASCADE
);

CREATE TABLE enrollment_note (
    id UUID PRIMARY KEY,
    enrollment_id UUID NOT NULL,
    author_id UUID NOT NULL,
    message VARCHAR(2000) NOT NULL,
    pinned BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_note_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollment(id) ON DELETE CASCADE,
    CONSTRAINT fk_note_author FOREIGN KEY (author_id) REFERENCES user_account(id)
);

CREATE TABLE audit_event (
    id UUID PRIMARY KEY,
    user_id UUID,
    event_type VARCHAR(80) NOT NULL,
    entity_type VARCHAR(80) NOT NULL,
    entity_id VARCHAR(100),
    occurred_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    description VARCHAR(500) NOT NULL,
    correlation_id VARCHAR(100),
    CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES user_account(id)
);

CREATE INDEX idx_user_email ON user_account(email);
CREATE INDEX idx_refresh_session_hash ON refresh_session(token_hash);
CREATE INDEX idx_enrollment_group ON enrollment(group_id);
CREATE INDEX idx_enrollment_status ON enrollment(status);
CREATE INDEX idx_enrollment_archived ON enrollment(archived);
CREATE INDEX idx_enrollment_priority ON enrollment(priority_score);
CREATE INDEX idx_enrollment_search ON enrollment(child_full_name, parent_full_name, external_code);
CREATE INDEX idx_audit_occurred_at ON audit_event(occurred_at DESC);
