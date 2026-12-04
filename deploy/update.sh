#!/usr/bin/env bash
# 방안 B(수동 배포): 서버에서 최신 코드를 받아 빌드하고 다시 켠다.
# 사용: bash /opt/suseongbo/src/deploy/update.sh
set -e
cd /opt/suseongbo/src
echo "== 1. 최신 코드 받기"
git pull --ff-only
echo "== 2. 빌드 (화면 + 서버를 jar 하나로, 3~6분)"
bash build-all.sh
echo "== 3. 교체 후 재시작"
cp backend/target/scheduler-1.0.0.jar /opt/suseongbo/app.jar
sudo systemctl restart suseongbo
sleep 15
systemctl is-active suseongbo && echo "배포 완료: https://suseongbo.com" || (journalctl -u suseongbo -n 50; exit 1)
