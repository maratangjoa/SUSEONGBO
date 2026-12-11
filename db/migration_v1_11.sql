-- v1.11: 푸시 발송 대기열 (기기별 발송 작업, 재시도·상태 기록)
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
