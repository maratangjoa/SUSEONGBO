#!/usr/bin/env bash
# EC2(Ubuntu 26.04 LTS 권장, 24.04 도 가능) 처음 한 번만 실행: 프로그램 설치 + 서비스 등록
# 사용: bash setup-ec2.sh
set -e
echo "== 1. 프로그램 설치 (Java 25, Nginx, HTTPS 인증서 도구, Git)"
sudo apt-get update -y
sudo apt-get install -y openjdk-25-jdk-headless nginx certbot python3-certbot-nginx git maven
java -version 2>&1 | head -1   # openjdk 25 이어야 함
echo "== 2. Node.js 22 (방안 B: 서버에서 화면 빌드할 때 필요)"
. /etc/os-release
if [ "${VERSION_ID%%.*}" -ge 26 ]; then
  sudo apt-get install -y nodejs npm          # 26.04 기본 저장소에 Node 22 포함
else
  curl -fsSL https://deb.nodesource.com/setup_22.x | sudo -E bash -   # 24.04 는 기본이 Node 18 이라 따로 설치
  sudo apt-get install -y nodejs
fi
NGINX_MINOR=$(nginx -v 2>&1 | sed -E 's/.*nginx\/1\.([0-9]+).*/\1/')
if [ "$NGINX_MINOR" -lt 25 ]; then
  echo "※ Nginx 1.$NGINX_MINOR: deploy/nginx/suseongbo.conf 의 'http2 on;' 줄을 지우고 'listen 443 ssl http2;' 로 바꿔 주세요"
fi
echo "== 3. 메모리 부족 대비 스왑 2GB"
if [ ! -f /swapfile ]; then
  sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
  echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
fi
echo "== 4. 앱 폴더와 서비스"
sudo mkdir -p /opt/suseongbo && sudo chown ubuntu:ubuntu /opt/suseongbo
[ -d /opt/suseongbo/src ] || git clone https://github.com/maratangjoa/SUSEONGBO.git /opt/suseongbo/src
sudo cp /opt/suseongbo/src/deploy/suseongbo.service /etc/systemd/system/
sudo cp /opt/suseongbo/src/deploy/nginx/ratelimit.conf /etc/nginx/conf.d/00-ratelimit.conf
sudo systemctl daemon-reload && sudo systemctl enable suseongbo
echo ""
echo "다음: /opt/suseongbo/.env 작성 → HTTPS 발급(가이드 4단계) → bash /opt/suseongbo/src/deploy/update.sh"
