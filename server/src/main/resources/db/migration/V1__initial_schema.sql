CREATE TABLE students (
    id BIGSERIAL PRIMARY KEY,
    enrollment_no VARCHAR(50) NOT NULL,
    registration_no VARCHAR(50) NOT NULL,
    department VARCHAR(100) NOT NULL,
    course VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT now(),
    UNIQUE (enrollment_no, registration_no)
);

CREATE TABLE exams (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP NOT NULL,
    duration_minutes INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED'
);

CREATE TABLE exam_enrollment (
    id BIGSERIAL PRIMARY KEY,
    exam_id BIGINT NOT NULL REFERENCES exams(id),
    student_id BIGINT NOT NULL REFERENCES students(id),
    UNIQUE (exam_id, student_id)
);

CREATE TABLE problems (
    id BIGSERIAL PRIMARY KEY,
    exam_id BIGINT NOT NULL REFERENCES exams(id),
    title VARCHAR(200) NOT NULL,
    statement TEXT NOT NULL,
    constraints TEXT,
    starter_code_java TEXT,
    starter_code_cpp TEXT,
    starter_code_python TEXT,
    time_limit_ms INT NOT NULL DEFAULT 2000,
    memory_limit_mb INT NOT NULL DEFAULT 256
);

CREATE TABLE test_cases (
    id BIGSERIAL PRIMARY KEY,
    problem_id BIGINT NOT NULL REFERENCES problems(id),
    input TEXT NOT NULL,
    expected_output TEXT NOT NULL,
    is_sample BOOLEAN NOT NULL DEFAULT false
);

CREATE TABLE exam_sessions (
    id BIGSERIAL PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students(id),
    exam_id BIGINT NOT NULL REFERENCES exams(id),
    login_time TIMESTAMP NOT NULL DEFAULT now(),
    last_heartbeat TIMESTAMP,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
);

CREATE TABLE submissions (
    id BIGSERIAL PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students(id),
    problem_id BIGINT NOT NULL REFERENCES problems(id),
    exam_id BIGINT NOT NULL REFERENCES exams(id),
    language VARCHAR(20) NOT NULL,
    code TEXT NOT NULL,
    verdict VARCHAR(20),
    score INT DEFAULT 0,
    submitted_at TIMESTAMP NOT NULL DEFAULT now(),
    is_autosubmit BOOLEAN NOT NULL DEFAULT false
);

CREATE TABLE violations (
    id BIGSERIAL PRIMARY KEY,
    session_id BIGINT NOT NULL REFERENCES exam_sessions(id),
    type VARCHAR(30) NOT NULL,
    detail TEXT,
    timestamp TIMESTAMP NOT NULL DEFAULT now()
);

CREATE TABLE login_audit (
    id BIGSERIAL PRIMARY KEY,
    raw_qr_payload TEXT NOT NULL,
    parsed_enrollment_no VARCHAR(50),
    parsed_registration_no VARCHAR(50),
    success BOOLEAN NOT NULL,
    reason VARCHAR(200),
    timestamp TIMESTAMP NOT NULL DEFAULT now()
);
