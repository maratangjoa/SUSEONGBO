-- v1.5: 알림 종류별 on/off 설정 (행이 없으면 기본 ON)
CREATE TABLE IF NOT EXISTS notification_settings (
    id          BIGSERIAL PRIMARY KEY,
    member_id   BIGINT      NOT NULL REFERENCES members (id) ON DELETE CASCADE,
    type        VARCHAR(30) NOT NULL,
    enabled     BOOLEAN     NOT NULL DEFAULT TRUE,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_notification_settings UNIQUE (member_id, type)
);
CREATE INDEX IF NOT EXISTS idx_notification_settings_off ON notification_settings (type) WHERE enabled = FALSE;

ALTER TABLE notification_settings ENABLE ROW LEVEL SECURITY;
