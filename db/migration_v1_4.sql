-- v1.4: 공식일정 = 누구나 원하는 날·시간에 참여를 등록하는 자유 모임 (방장이 여는 일정 아님)
--       날짜당 1행(그날의 방 번호만 보관), 그날 처음 참여 등록 시 자동 생성
ALTER TABLE official_schedules DROP COLUMN IF EXISTS title;
ALTER TABLE official_schedules DROP COLUMN IF EXISTS start_time;
ALTER TABLE official_schedules DROP COLUMN IF EXISTS end_time;
ALTER TABLE official_schedules DROP COLUMN IF EXISTS memo;
ALTER TABLE official_schedules DROP COLUMN IF EXISTS created_by;
