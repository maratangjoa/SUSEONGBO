-- v1.3: 장소는 항상 같으므로 '장소' 대신 '방 번호'(나중에 수정 가능)
ALTER TABLE meetups RENAME COLUMN location TO room;
ALTER TABLE meetups ALTER COLUMN room TYPE VARCHAR(30);
ALTER TABLE official_schedules RENAME COLUMN location TO room;
ALTER TABLE official_schedules ALTER COLUMN room TYPE VARCHAR(30);
