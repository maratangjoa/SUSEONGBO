#!/usr/bin/env bash
# 휴대폰 푸시 알림 키(VAPID)를 만들어 .env 에 넣고 앱을 재시작한다.
# 사용(서버 root): bash /opt/suseongbo/src/deploy/add-vapid.sh
# - 이미 올바른 키가 있으면 아무것도 바꾸지 않음 (키를 바꾸면 기존 푸시 구독이 끊기므로)
set -euo pipefail
ENV_FILE="${1:-/opt/suseongbo/.env}"

[ -f "$ENV_FILE" ] || { echo "❌ $ENV_FILE 가 없어요"; exit 1; }

cur=$(grep -E '^VAPID_PUBLIC_KEY=' "$ENV_FILE" | head -1 | cut -d= -f2- || true)
if [ -n "$cur" ] && [[ "$cur" =~ ^[A-Za-z0-9_-]{80,}$ ]]; then
  echo "✅ 이미 VAPID 키가 있어요. 바꾸지 않습니다."
  exit 0
fi

tmp=$(mktemp)
openssl ecparam -name prime256v1 -genkey -noout -out "$tmp"
PUB=$(openssl ec -in "$tmp" -pubout -outform DER 2>/dev/null | tail -c 65 | base64 -w0 | tr '/+' '_-' | tr -d '=')
PRIV=$(openssl ec -in "$tmp" -outform DER 2>/dev/null | tail -c +8 | head -c 32 | base64 -w0 | tr '/+' '_-' | tr -d '=')
rm -f "$tmp"
[ ${#PUB} -eq 87 ] && [ ${#PRIV} -eq 43 ] || { echo "❌ 키 생성 실패"; exit 1; }

# 잘못된(빈 값, \$VPUB 같은 글자) 기존 줄 제거 후 추가
sed -i '/^VAPID_PUBLIC_KEY=/d; /^VAPID_PRIVATE_KEY=/d' "$ENV_FILE"
grep -q '^VAPID_SUBJECT=' "$ENV_FILE" || echo "VAPID_SUBJECT=https://suseongbo.com" >> "$ENV_FILE"
printf 'VAPID_PUBLIC_KEY=%s\nVAPID_PRIVATE_KEY=%s\n' "$PUB" "$PRIV" >> "$ENV_FILE"
chown ubuntu:ubuntu "$ENV_FILE" 2>/dev/null || true
chmod 600 "$ENV_FILE"
echo "✅ VAPID 키 추가 완료"

if systemctl list-unit-files suseongbo.service >/dev/null 2>&1; then
  systemctl restart suseongbo && echo "✅ 앱 재시작 (1~2분 뒤 켜짐)"
fi
