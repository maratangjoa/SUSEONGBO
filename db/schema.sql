-- =========================================================
-- 수성보 스케줄러 (SSB Scheduler) - Supabase(PostgreSQL) 스키마 v1.12
-- (이미 만든 DB: v1.0→migration_v1_1, v1.1→v1_2, v1.2→v1_3, v1.3→v1_4, v1.4→v1_5, v1.5·v1.6→v1_7, v1.7→v1_8, v1.8→v1_9, v1.9→v1_10, v1.10→v1_11, v1.11→v1_12 을 차례로 실행)
-- Supabase 대시보드 > SQL Editor 에 붙여넣고 Run
-- =========================================================

CREATE TABLE IF NOT EXISTS members (
    id               BIGSERIAL PRIMARY KEY,
    password_hash    VARCHAR(100) NOT NULL,
    name             VARCHAR(20)  NOT NULL,
    birth_year       SMALLINT     NOT NULL,
    gender           CHAR(1)      NOT NULL CHECK (gender IN ('M', 'F')),
    email            VARCHAR(100) NOT NULL,
    preferred_games  VARCHAR(400),            -- 장르 코드 쉼표 구분 (18종, MemberDtos.GAME_CODES)
    bio              VARCHAR(100),            -- 기타 사항
    profile_public   BOOLEAN      NOT NULL DEFAULT true,  -- 추가 정보 공개 여부
    role             VARCHAR(10)  NOT NULL DEFAULT 'MEMBER'  CHECK (role IN ('OWNER', 'MANAGER', 'MEMBER')),
    status           VARCHAR(10)  NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACTIVE', 'DORMANT')),
    approved_at      TIMESTAMPTZ,
    last_attended_on     DATE,                         -- 마지막 실제 출석일
    activity_base_on     DATE,                         -- 휴면 계산 기준일 (승인·휴면 해제·기능 오픈)
    dormancy_warn_level  SMALLINT NOT NULL DEFAULT 0,  -- 0 없음, 1 2주 전 경고, 2 1주 전 경고
    dormant_at           TIMESTAMPTZ,
    release_requested_at TIMESTAMPTZ,
    last_login_at    TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_members_name     UNIQUE (name),
    CONSTRAINT uq_members_email    UNIQUE (email)
);
CREATE INDEX IF NOT EXISTS idx_members_status ON members (status);
CREATE UNIQUE INDEX IF NOT EXISTS uq_members_email_lower ON members (lower(email));

-- 이전 회원 (탈퇴·추방·가입 거절): 회원 테이블에서 지우고 최소 정보만 보관, 재가입 차단 확인용
CREATE TABLE IF NOT EXISTS former_members (
    id          BIGINT       PRIMARY KEY,               -- 원래 회원번호
    name        VARCHAR(20)  NOT NULL,
    email       VARCHAR(100) NOT NULL,
    gender      CHAR(1)      NOT NULL CHECK (gender IN ('M', 'F')),
    birth_year  SMALLINT     NOT NULL,
    status      VARCHAR(10)  NOT NULL CHECK (status IN ('WITHDRAWN', 'BANNED', 'REJECTED')),
    removed_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    removed_by  BIGINT,
    joined_at   TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_former_members_email ON former_members (lower(email));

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

-- 공식일정: 날짜당 1행. 누구나 원하는 시간에 참여 등록(자유 모임), 그날 처음 등록 시 자동 생성
CREATE TABLE IF NOT EXISTS official_schedules (
    id             BIGSERIAL PRIMARY KEY,
    schedule_date  DATE         NOT NULL UNIQUE,
    room           VARCHAR(30),              -- 그날 방 번호 (장소는 고정, 나중에 정해도 됨)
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
    host_id      BIGINT       REFERENCES members (id) ON DELETE SET NULL,   -- 주최자 삭제 시 빈칸, 지난 벙 기록은 남김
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
ALTER TABLE former_members          ENABLE ROW LEVEL SECURITY;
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

-- 알림 종류별 on/off (행이 없으면 기본 ON)
CREATE TABLE IF NOT EXISTS notification_settings (
    id          BIGSERIAL PRIMARY KEY,
    member_id   BIGINT      NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    type        VARCHAR(30) NOT NULL,
    enabled     BOOLEAN     NOT NULL DEFAULT TRUE,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_notification_settings UNIQUE (member_id, type)
);
CREATE INDEX IF NOT EXISTS idx_notification_settings_off ON notification_settings (type) WHERE enabled = FALSE;

ALTER TABLE notifications      ENABLE ROW LEVEL SECURITY;
ALTER TABLE push_subscriptions ENABLE ROW LEVEL SECURITY;
ALTER TABLE notification_settings ENABLE ROW LEVEL SECURITY;

-- v1.8 출석·노쇼·보유 게임·게임 메모
-- 2) 출석 기록: 벙·공식일정 시작 2시간 뒤 자동 기록, 노쇼 확정 시 canceled_at
CREATE TABLE IF NOT EXISTS attendances (
    id           BIGSERIAL PRIMARY KEY,
    member_id    BIGINT       NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    source_type  VARCHAR(10)  NOT NULL CHECK (source_type IN ('MEETUP', 'OFFICIAL')),
    source_id    BIGINT       NOT NULL,              -- 벙 id 또는 공식일정(날짜) id. 원본이 지워져도 기록은 남김
    attended_on  DATE         NOT NULL,
    title        VARCHAR(120) NOT NULL,              -- 화면 표시용 (벙 제목 / 공식일정 날짜)
    canceled_at  TIMESTAMPTZ,
    canceled_by  BIGINT       REFERENCES members (id) ON DELETE SET NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_attendance UNIQUE (member_id, source_type, source_id)
);
CREATE INDEX IF NOT EXISTS idx_attendances_member ON attendances (member_id, attended_on DESC);
CREATE INDEX IF NOT EXISTS idx_attendances_source ON attendances (source_type, source_id);

-- 3) 노쇼 신고: 같은 일정 참석자가 신고 → 방장·부방장이 확정(출석 취소) 또는 기각
CREATE TABLE IF NOT EXISTS noshow_reports (
    id             BIGSERIAL PRIMARY KEY,
    attendance_id  BIGINT       NOT NULL REFERENCES attendances (id) ON DELETE CASCADE,
    reporter_id    BIGINT       REFERENCES members (id) ON DELETE SET NULL,
    reason         VARCHAR(200),
    status         VARCHAR(10)  NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'DISMISSED')),
    decided_by     BIGINT       REFERENCES members (id) ON DELETE SET NULL,
    decided_at     TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_noshow_report UNIQUE (attendance_id, reporter_id)
);
CREATE INDEX IF NOT EXISTS idx_noshow_pending ON noshow_reports (status) WHERE status = 'PENDING';

-- 4) 보유 보드게임 (프로필에 표시)
CREATE TABLE IF NOT EXISTS member_games (
    id          BIGSERIAL PRIMARY KEY,
    member_id   BIGINT      NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    name        VARCHAR(50) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_member_games ON member_games (member_id, lower(name));

-- 5) 게임 메모 (본인만 봄). 벙 출석 시 벙 제목으로 자동 추가
CREATE TABLE IF NOT EXISTS game_notes (
    id          BIGSERIAL PRIMARY KEY,
    member_id   BIGINT        NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    title       VARCHAR(100)  NOT NULL,
    content     VARCHAR(1000),
    played_on   DATE,
    meetup_id   BIGINT,                              -- 자동 추가된 메모의 원본 벙 (중복 방지용)
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_game_notes_member ON game_notes (member_id, updated_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS uq_game_notes_meetup ON game_notes (member_id, meetup_id) WHERE meetup_id IS NOT NULL;

ALTER TABLE attendances    ENABLE ROW LEVEL SECURITY;
ALTER TABLE noshow_reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE member_games   ENABLE ROW LEVEL SECURITY;
ALTER TABLE game_notes     ENABLE ROW LEVEL SECURITY;


-- 공식일정에 '오늘 가져올 게임' (회원·날짜별, 최대 5개). 참여 시간을 바꿔도 유지되도록 참여 행이 아니라 (공식일정, 회원) 에 묶음
CREATE TABLE IF NOT EXISTS official_bring_games (
    id                    BIGSERIAL PRIMARY KEY,
    official_schedule_id  BIGINT      NOT NULL REFERENCES official_schedules (id) ON DELETE CASCADE,
    member_id             BIGINT      NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    name                  VARCHAR(30) NOT NULL,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_official_bring_games ON official_bring_games (official_schedule_id, member_id, lower(name));
ALTER TABLE official_bring_games ENABLE ROW LEVEL SECURITY;

-- ---------------------------------------------------------
-- v1.11 푸시 발송 대기열 (기기별 발송 작업, 재시도·상태 기록)
-- 알림 저장과 같은 트랜잭션에서 기기마다 1행씩 PENDING 으로 넣고, 서버의 푸시 일꾼이 꺼내서 보냄
-- 서버가 재시작돼도 PENDING 은 그대로 남아 이어서 보냄. 끝난 작업(SUCCESS/FAIL/SKIPPED/EXPIRED)은 7일 뒤 자동 삭제
CREATE TABLE IF NOT EXISTS push_jobs (
    id               BIGSERIAL PRIMARY KEY,
    notification_id  BIGINT       NOT NULL REFERENCES notifications (id) ON DELETE CASCADE,
    subscription_id  BIGINT       REFERENCES push_subscriptions (id) ON DELETE SET NULL,  -- 기기 해제되면 NULL → 건너뜀
    meetup_id        BIGINT,                                  -- 벙 알림이면 벙 id (벙이 지워져도 남김, 보내기 직전 상태 확인용)
    status           VARCHAR(12)  NOT NULL DEFAULT 'PENDING'
                     CHECK (status IN ('PENDING', 'PROCESSING', 'SUCCESS', 'FAIL', 'SKIPPED', 'EXPIRED')),
    attempts         SMALLINT     NOT NULL DEFAULT 0,
    next_attempt_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_code        VARCHAR(10),                             -- 마지막 응답 코드 (예: 201, 403, TIMEOUT)
    last_error       VARCHAR(200),                            -- 실패·건너뜀 이유
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_push_jobs UNIQUE (notification_id, subscription_id)  -- 같은 알림을 같은 기기에 두 번 넣지 않음
);
CREATE INDEX IF NOT EXISTS idx_push_jobs_due ON push_jobs (next_attempt_at) WHERE status = 'PENDING';
CREATE INDEX IF NOT EXISTS idx_push_jobs_done ON push_jobs (updated_at) WHERE status IN ('SUCCESS', 'FAIL', 'SKIPPED', 'EXPIRED');
ALTER TABLE push_jobs ENABLE ROW LEVEL SECURITY;

-- v1.12 시작 1시간 전 알림 (벙·공식일정), 보낸 기록으로 같은 알림을 두 번 보내지 않음
ALTER TABLE meetups ADD COLUMN IF NOT EXISTS reminded_at TIMESTAMPTZ;                  -- 벙 1시간 전 알림 보낸 시각 (시간을 바꾸면 비움)
ALTER TABLE official_participations ADD COLUMN IF NOT EXISTS reminded_at TIMESTAMPTZ;  -- 본인 참여 1시간 전 알림 보낸 시각

-- 최초 방장 지정: 앱에서 회원가입한 뒤 아래 실행 (아이디 바꿔서)
-- UPDATE members SET role = 'OWNER', status = 'ACTIVE', approved_at = now() WHERE email = '내이메일@gmail.com';
-- ---------------------------------------------------------
