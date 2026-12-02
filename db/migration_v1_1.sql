-- v1.0 스키마로 이미 테이블을 만든 경우에만 실행 (Supabase SQL Editor)
ALTER TABLE members ADD COLUMN IF NOT EXISTS bio VARCHAR(100);
ALTER TABLE members ADD COLUMN IF NOT EXISTS profile_public BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE members ADD COLUMN IF NOT EXISTS withdrawn_at TIMESTAMPTZ;
ALTER TABLE members ALTER COLUMN preferred_games TYPE VARCHAR(100);
ALTER TABLE members DROP CONSTRAINT IF EXISTS members_status_check;
ALTER TABLE members ADD CONSTRAINT members_status_check
    CHECK (status IN ('PENDING', 'ACTIVE', 'REJECTED', 'BANNED', 'WITHDRAWN'));

ALTER TABLE meetups DROP CONSTRAINT IF EXISTS meetups_category_check;
ALTER TABLE meetups ADD CONSTRAINT meetups_category_check
    CHECK (category IN ('STRATEGY', 'PARTY', 'MAFIA', 'MURDER', 'COMPETITION', 'ETC'));

-- 기존 참여 기록은 이미 확정된 것이므로 CONFIRMED 로 채운 뒤, 새 신청부터 PENDING
ALTER TABLE meetup_participants ADD COLUMN IF NOT EXISTS status VARCHAR(10) NOT NULL DEFAULT 'CONFIRMED'
    CHECK (status IN ('PENDING', 'CONFIRMED'));
ALTER TABLE meetup_participants ALTER COLUMN status SET DEFAULT 'PENDING';
ALTER TABLE meetup_participants ADD COLUMN IF NOT EXISTS decided_at TIMESTAMPTZ;
CREATE INDEX IF NOT EXISTS idx_meetup_participants_status ON meetup_participants (meetup_id, status);

-- 선호 게임: 한글 값 → 코드 (v1.0 에서 저장된 값이 있을 때)
UPDATE members SET preferred_games = NULLIF(array_to_string(ARRAY(
    SELECT CASE trim(g) WHEN '전략' THEN 'STRATEGY' WHEN '파티게임' THEN 'PARTY' WHEN '파티' THEN 'PARTY'
                        WHEN '마피아' THEN 'MAFIA' WHEN '머더미스터리' THEN 'MURDER' END
    FROM unnest(string_to_array(preferred_games, ',')) AS g
    WHERE trim(g) IN ('전략', '파티게임', '파티', '마피아', '머더미스터리')), ','), '')
WHERE preferred_games IS NOT NULL;
