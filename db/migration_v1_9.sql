-- v1.9: 선호 게임 장르 18종으로 확장 (코드가 길어져 칸을 400자로)
ALTER TABLE members ALTER COLUMN preferred_games TYPE VARCHAR(400);
