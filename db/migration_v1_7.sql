-- v1.7: 이메일 로그인, 이전 회원(B 테이블), 탈퇴·추방·가입 거절 시 회원 테이블에서 삭제

-- 1) 이전 회원 테이블 (탈퇴·추방·가입 거절된 회원의 최소 정보, 재가입 차단 확인용)
CREATE TABLE IF NOT EXISTS former_members (
    id          BIGINT       PRIMARY KEY,               -- 원래 회원번호 (members.id)
    name        VARCHAR(20)  NOT NULL,
    email       VARCHAR(100) NOT NULL,
    gender      CHAR(1)      NOT NULL CHECK (gender IN ('M', 'F')),
    birth_year  SMALLINT     NOT NULL,                  -- 나이는 해마다 바뀌어 출생연도로 저장
    status      VARCHAR(10)  NOT NULL CHECK (status IN ('WITHDRAWN', 'BANNED', 'REJECTED')),
    removed_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),   -- 탈퇴 30일 재가입 제한 계산용
    removed_by  BIGINT,                                 -- 처리한 관리자 회원번호 (본인 탈퇴는 NULL)
    joined_at   TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_former_members_email ON former_members (lower(email));
ALTER TABLE former_members ENABLE ROW LEVEL SECURITY;

-- 2) 기존 탈퇴·추방·거절 회원 옮기기
INSERT INTO former_members (id, name, email, gender, birth_year, status, removed_at, joined_at)
SELECT id, name, email, gender, birth_year, status, COALESCE(withdrawn_at, updated_at), created_at
FROM members WHERE status IN ('WITHDRAWN', 'BANNED', 'REJECTED')
ON CONFLICT (id) DO NOTHING;

-- 3) 주최자가 삭제돼도 지난 벙 기록은 남김 (주최자 칸만 비움)
ALTER TABLE meetups ALTER COLUMN host_id DROP NOT NULL;
ALTER TABLE meetups DROP CONSTRAINT IF EXISTS meetups_host_id_fkey;
ALTER TABLE meetups ADD CONSTRAINT meetups_host_id_fkey
    FOREIGN KEY (host_id) REFERENCES members (id) ON DELETE SET NULL;

-- 4) 회원 테이블에서 삭제 (참여·알림·토큰은 ON DELETE CASCADE 로 함께 삭제)
DELETE FROM members WHERE status IN ('WITHDRAWN', 'BANNED', 'REJECTED');

-- 5) 이메일 로그인: 아이디 칸 제거, 상태는 승인 대기·활동만
ALTER TABLE members DROP CONSTRAINT IF EXISTS uq_members_login_id;
ALTER TABLE members DROP COLUMN IF EXISTS login_id;
ALTER TABLE members DROP COLUMN IF EXISTS withdrawn_at;
ALTER TABLE members DROP CONSTRAINT IF EXISTS members_status_check;
ALTER TABLE members ADD CONSTRAINT members_status_check CHECK (status IN ('PENDING', 'ACTIVE'));
CREATE UNIQUE INDEX IF NOT EXISTS uq_members_email_lower ON members (lower(email));  -- 대소문자만 다른 이메일 중복 방지

-- 6) 방 번호: 한 개, 20~33번
UPDATE meetups SET room = NULL WHERE room IS NOT NULL AND room !~ '^(2[0-9]|3[0-3])$';
UPDATE official_schedules SET room = NULL WHERE room IS NOT NULL AND room !~ '^(2[0-9]|3[0-3])$';
