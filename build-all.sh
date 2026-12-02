#!/usr/bin/env bash
# 배포 방안 A: React 빌드 결과를 Spring JAR 안에 넣어 하나의 파일로 만든다.
set -e
cd "$(dirname "$0")"
(cd frontend && npm ci && npm run build)
rm -rf backend/src/main/resources/static
mkdir -p backend/src/main/resources/static
cp -r frontend/dist/* backend/src/main/resources/static/
(cd backend && mvn -q -DskipTests package)
echo "완료: backend/target/scheduler-1.0.0.jar"
