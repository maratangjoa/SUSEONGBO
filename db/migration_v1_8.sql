-- v1.8 출석·휴면·노쇼·보유 게임·게임 메모
-- 기존 앱(v1.7)이 돌아가는 중에 적용해도 안전: 컬럼·테이블 추가와 상태값 확장만 한다.

-- 1) 회원: 휴면 상태 + 출석 기준일
ALTER TABLE members DROP CONSTRAINT IF EXISTS members_status_check;
ALTER TABLE members ADD CONSTRAINT members_status_check CHECK (status IN ('PENDING', 'ACTIVE', 'DORMANT'));

ALTER TABLE members ADD COLUMN IF NOT EXISTS last_attended_on     DATE;          -- 마지막 실제 출석일 (출석 취소 시 다시 계산)
ALTER TABLE members ADD COLUMN IF NOT EXISTS activity_base_on     DATE;          -- 휴면 계산 기준일 (승인일·휴면 해제일·기능 오픈일)
ALTER TABLE members ADD COLUMN IF NOT EXISTS dormancy_warn_level  SMALLINT NOT NULL DEFAULT 0; -- 0 없음, 1 2주 전 경고, 2 1주 전 경고
ALTER TABLE members ADD COLUMN IF NOT EXISTS dormant_at           TIMESTAMPTZ;   -- 휴면 전환 시각
ALTER TABLE members ADD COLUMN IF NOT EXISTS release_requested_at TIMESTAMPTZ;   -- 휴면 해제 요청 시각

-- 기능 오픈일부터 30일을 센다 (기존 회원 모두 오늘을 기준일로)
UPDATE members SET activity_base_on = (now() AT TIME ZONE 'Asia/Seoul')::date WHERE activity_base_on IS NULL;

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
