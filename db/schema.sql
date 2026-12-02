-- =========================================================
-- 수성보 스케줄러 (SSB Scheduler) - Supabase(PostgreSQL) 스키마 v1.3
-- (이미 만든 DB: v1.0→migration_v1_1, v1.1→migration_v1_2, v1.2→migration_v1_3 만 차례로 실행)
-- Supabase 대시보드 > SQL Editor 에 붙여넣고 Run
-- =========================================================

CREATE TABLE IF NOT EXISTS members (
    id               BIGSERIAL PRIMARY KEY,
    login_id         VARCHAR(30)  NOT NULL,
    password_hash    VARCHAR(100) NOT NULL,
    name             VARCHAR(20)  NOT NULL,
    birth_year       SMALLINT     NOT NULL,
    gender           CHAR(1)      NOT NULL CHECK (gender IN ('M', 'F')),
    email            VARCHAR(100) NOT NULL,
    preferred_games  VARCHAR(100),            -- 코드 쉼표 구분: STRATEGY,PARTY,MAFIA,MURDER
    bio              VARCHAR(100),            -- 기타 사항
    profile_public   BOOLEAN      NOT NULL DEFAULT true,  -- 추가 정보 공개 여부
    role             VARCHAR(10)  NOT NULL DEFAULT 'MEMBER'  CHECK (role IN ('OWNER', 'MANAGER', 'MEMBER')),
    status           VARCHAR(10)  NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACTIVE', 'REJECTED', 'BANNED', 'WITHDRAWN')),
    approved_at      TIMESTAMPTZ,
    last_login_at    TIMESTAMPTZ,
    withdrawn_at     TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_members_login_id UNIQUE (login_id),
    CONSTRAINT uq_members_name     UNIQUE (name),
    CONSTRAINT uq_members_email    UNIQUE (email)
);
CREATE INDEX IF NOT EXISTS idx_members_status ON members (status);

CREATE TABLE IF NOT EXISTS refresh_tokens (
    id          BIGSERIAL PRIMARY KEY,
    member_id   BIGINT      NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    token_hash  VARCHAR(64) NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS password_reset_codes (
    id          BIGSERIAL PRIMARY KEY,
    member_id   BIGINT      NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    code_hash   VARCHAR(64) NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    used        BOOLEAN     NOT NULL DEFAULT false,
    attempts    SMALLINT    NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS notices (
    id          BIGSERIAL PRIMARY KEY,
    category    VARCHAR(10)  NOT NULL CHECK (category IN ('NOTICE', 'RULE', 'GUIDE')),
    title       VARCHAR(100) NOT NULL,
    content     TEXT         NOT NULL,
    pinned      BOOLEAN      NOT NULL DEFAULT false,
    author_id   BIGINT       REFERENCES members (id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_notices_category ON notices (category, pinned, created_at DESC);

CREATE TABLE IF NOT EXISTS official_schedules (
    id             BIGSERIAL PRIMARY KEY,
    schedule_date  DATE         NOT NULL UNIQUE,
    title          VARCHAR(100) NOT NULL DEFAULT '공식 일정',
    start_time     TIME         NOT NULL,
    end_time       TIME         NOT NULL,
    room           VARCHAR(30),              -- 방 번호 (장소는 고정, 나중에 정해도 됨)
    memo           VARCHAR(500),
    created_by     BIGINT       REFERENCES members (id) ON DELETE SET NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS official_participations (
    id                    BIGSERIAL PRIMARY KEY,
    official_schedule_id  BIGINT      NOT NULL REFERENCES official_schedules (id) ON DELETE CASCADE,
    member_id             BIGINT      NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    guest_name            VARCHAR(20),
    guest_birth_year      SMALLINT,
    guest_gender          CHAR(1),
    start_time            TIME        NOT NULL,
    end_time              TIME        NOT NULL,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_official_member_self
    ON official_participations (official_schedule_id, member_id) WHERE guest_name IS NULL;

CREATE TABLE IF NOT EXISTS meetups (
    id           BIGSERIAL PRIMARY KEY,
    category     VARCHAR(15)  NOT NULL CHECK (category IN ('STRATEGY', 'PARTY', 'MAFIA', 'MURDER', 'COMPETITION', 'ETC')),
    title        VARCHAR(100) NOT NULL,
    gm_name      VARCHAR(20),
    meetup_date  DATE         NOT NULL,
    start_time   TIME         NOT NULL,
    end_time     TIME         NOT NULL,
    room         VARCHAR(30),                -- 방 번호 (장소는 고정, 나중에 정해도 됨)
    capacity     SMALLINT     NOT NULL CHECK (capacity BETWEEN 2 AND 30),
    description  TEXT,
    host_id      BIGINT       NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    status       VARCHAR(10)  NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'CLOSED', 'CANCELED')),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_meetups_date ON meetups (meetup_date);

CREATE TABLE IF NOT EXISTS meetup_participants (
    id                BIGSERIAL PRIMARY KEY,
    meetup_id         BIGINT      NOT NULL REFERENCES meetups (id) ON DELETE CASCADE,
    member_id         BIGINT      NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    guest_name        VARCHAR(20),
    guest_birth_year  SMALLINT,
    guest_gender      CHAR(1),
    status            VARCHAR(10) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'CONFIRMED')),
    decided_at        TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_meetup_participants_status ON meetup_participants (meetup_id, status);
CREATE UNIQUE INDEX IF NOT EXISTS uq_meetup_member_self
    ON meetup_participants (meetup_id, member_id) WHERE guest_name IS NULL;

-- Supabase 자동 REST API 로 외부에서 직접 읽고 쓰는 것을 막기 위해 RLS 를 켭니다.
-- (Spring 서버는 postgres 계정(테이블 소유자)으로 접속하므로 영향 없음)
ALTER TABLE members                 ENABLE ROW LEVEL SECURITY;
ALTER TABLE refresh_tokens          ENABLE ROW LEVEL SECURITY;
ALTER TABLE password_reset_codes    ENABLE ROW LEVEL SECURITY;
ALTER TABLE notices                 ENABLE ROW LEVEL SECURITY;
ALTER TABLE official_schedules      ENABLE ROW LEVEL SECURITY;
ALTER TABLE official_participations ENABLE ROW LEVEL SECURITY;
ALTER TABLE meetups                 ENABLE ROW LEVEL SECURITY;
ALTER TABLE meetup_participants     ENABLE ROW LEVEL SECURITY;

-- v1.2 알림
CREATE TABLE IF NOT EXISTS notifications (
    id          BIGSERIAL PRIMARY KEY,
    member_id   BIGINT       NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    type        VARCHAR(30)  NOT NULL,
    title       VARCHAR(100) NOT NULL,
    body        VARCHAR(300),
    link        VARCHAR(200),
    read_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_notifications_member ON notifications (member_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_unread ON notifications (member_id) WHERE read_at IS NULL;

CREATE TABLE IF NOT EXISTS push_subscriptions (
    id          BIGSERIAL PRIMARY KEY,
    member_id   BIGINT       NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    endpoint    VARCHAR(500) NOT NULL UNIQUE,
    p256dh      VARCHAR(200) NOT NULL,
    auth        VARCHAR(100) NOT NULL,
    user_agent  VARCHAR(200),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_push_subscriptions_member ON push_subscriptions (member_id);

ALTER TABLE notifications      ENABLE ROW LEVEL SECURITY;
ALTER TABLE push_subscriptions ENABLE ROW LEVEL SECURITY;

-- ---------------------------------------------------------
-- 최초 방장 지정: 앱에서 회원가입한 뒤 아래 실행 (아이디 바꿔서)
-- UPDATE members SET role = 'OWNER', status = 'ACTIVE', approved_at = now() WHERE login_id = '내아이디';
-- ---------------------------------------------------------
