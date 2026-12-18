CREATE TABLE project (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    title       VARCHAR(255) NOT NULL,
    description TEXT,
    course_id   UUID        REFERENCES course (id) ON DELETE SET NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    due_date    TIMESTAMPTZ,
    created_by  UUID         REFERENCES app_user (id) ON DELETE SET NULL ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_project_status CHECK (status IN ('ACTIVE', 'COMPLETED'))
);

CREATE TABLE project_member (
    project_id  UUID        NOT NULL REFERENCES project (id) ON DELETE CASCADE,
    user_id     UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    role        VARCHAR(20) NOT NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    invited_by  UUID        REFERENCES app_user (id) ON DELETE SET NULL,
    invited_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    joined_at   TIMESTAMPTZ,
    PRIMARY KEY (project_id, user_id),
    CONSTRAINT chk_project_member_role CHECK (role IN ('OWNER', 'MEMBER')),
    CONSTRAINT chk_project_member_status CHECK (status IN ('PENDING', 'ACCEPTED'))
);

CREATE TABLE project_task (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id  UUID        NOT NULL REFERENCES project (id) ON DELETE CASCADE,
    title       VARCHAR(255) NOT NULL,
    description TEXT,
    status      VARCHAR(20) NOT NULL DEFAULT 'TODO',
    assignee_id UUID        REFERENCES app_user (id) ON DELETE SET NULL,
    due_date    TIMESTAMPTZ,
    created_by  UUID        REFERENCES app_user (id) ON DELETE SET NULL ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_project_task_status CHECK (status IN ('TODO', 'DOING', 'REVIEW', 'DONE'))
);

CREATE TABLE project_doc (
    id                 UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id         UUID         NOT NULL REFERENCES project (id) ON DELETE CASCADE,
    title              VARCHAR(255) NOT NULL,
    doc_type           VARCHAR(20)  NOT NULL,
    tag                VARCHAR(20)  NOT NULL DEFAULT 'OTHER',
    file_path          TEXT,
    original_file_name VARCHAR(255),
    content_type       VARCHAR(255),
    file_size_bytes    BIGINT,
    external_url       TEXT,
    uploaded_by        UUID          REFERENCES app_user (id) ON DELETE SET NULL ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_project_doc_type CHECK (doc_type IN ('PDF', 'DOCX', 'IMAGE', 'LINK', 'OTHER')),
    CONSTRAINT chk_project_doc_tag CHECK (tag IN ('GUIDELINE', 'REPORT', 'SLIDES', 'DESIGN', 'OTHER')),
    CONSTRAINT chk_project_doc_source CHECK (file_path IS NOT NULL OR external_url IS NOT NULL)
);

CREATE INDEX idx_project_member_user_status ON project_member (user_id, status);
CREATE INDEX idx_project_course_id ON project (course_id);
CREATE INDEX idx_project_task_project_status ON project_task (project_id, status);
CREATE INDEX idx_project_doc_project_tag ON project_doc (project_id, tag);
CREATE INDEX idx_project_task_project_assignee  ON project_task (project_id, assignee_id);
