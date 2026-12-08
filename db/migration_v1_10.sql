-- v1.10: 공식일정 '오늘 가져올 게임'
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
