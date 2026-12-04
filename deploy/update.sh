#!/usr/bin/env bash
# 방안 B(수동 배포): 서버에서 최신 코드를 받아 빌드하고 다시 켠다.
# 사용: bash /opt/suseongbo/src/deploy/update.sh   (root 로 실행해도 앱 계정으로 바꿔서 실행)
set -e
if [ "$(id -u)" -eq 0 ]; then
  exec sudo -u ubuntu -H bash "$0" "$@"
fi
cd /opt/suseongbo/src
echo "== 1. 최신 코드 받기"
git pull --ff-only
echo "== 2. 빌드 (화면 + 서버를 jar 하나로, 3~6분)"
bash build-all.sh
echo "== 3. 교체 후 재시작"
cp /opt/suseongbo/app.jar /opt/suseongbo/app.prev.jar 2>/dev/null || true
cp backend/target/scheduler-1.0.0.jar /opt/suseongbo/app.jar
sudo /usr/bin/systemctl restart suseongbo
sleep 20
if sudo /usr/bin/systemctl is-active suseongbo >/dev/null; then
  echo "배포 완료: https://suseongbo.com"
else
  journalctl -u suseongbo -n 50 --no-pager
  echo "❌ 안 켜졌어요. 되돌리려면: cp /opt/suseongbo/app.prev.jar /opt/suseongbo/app.jar && sudo systemctl restart suseongbo"
  exit 1
fi
