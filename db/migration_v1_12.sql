-- v1.12: 시작 1시간 전 알림 (벙·공식일정), 보낸 기록으로 같은 알림을 두 번 보내지 않음
ALTER TABLE meetups ADD COLUMN IF NOT EXISTS reminded_at TIMESTAMPTZ;                  -- 벙 1시간 전 알림 보낸 시각 (시간을 바꾸면 비움)
ALTER TABLE official_participations ADD COLUMN IF NOT EXISTS reminded_at TIMESTAMPTZ;  -- 본인 참여 1시간 전 알림 보낸 시각
