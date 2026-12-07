#!/usr/bin/env bash
# 서버 처음 한 번만 실행: 프로그램 설치 + 서비스 등록
# 대상: 네이버 클라우드(NCP) Ubuntu 24.04 (root 로 접속) / AWS EC2 Ubuntu 24.04·26.04 (ubuntu 로 접속) 모두 가능
# 사용: bash setup-server.sh      (여러 번 실행해도 안전)
set -euo pipefail

APP_USER=ubuntu
APP_DIR=/opt/suseongbo
REPO=https://github.com/maratangjoa/SUSEONGBO.git

if [ "$(id -u)" -eq 0 ]; then SUDO=""; else SUDO="sudo"; fi
as_app() { if [ -z "$SUDO" ]; then runuser -u "$APP_USER" -- "$@"; else sudo -u "$APP_USER" "$@"; fi; }
. /etc/os-release
MEM_MB=$(awk '/MemTotal/ {print int($2/1024)}' /proc/meminfo)
# 메모리 2GB 미만(NCP Micro 1GB 등): 서버에서 빌드하지 않음 → Node·Maven 생략(디스크·메모리 절약), 자동 배포(6-A) 전용
if [ "$MEM_MB" -lt 1800 ]; then LITE=1; else LITE=0; fi
echo "== 0. 확인: $PRETTY_NAME / $(uname -m) / 메모리 ${MEM_MB}MB $( [ $LITE = 1 ] && echo '→ 소형 서버 모드(빌드 도구 생략)')"

echo "== 1. 앱 실행 전용 계정($APP_USER)"
# NCP 는 root 계정만 있음 → 앱은 root 가 아닌 전용 계정으로 실행 (해킹돼도 피해 범위 축소)
if ! id "$APP_USER" >/dev/null 2>&1; then
  $SUDO useradd -m -s /bin/bash "$APP_USER"
fi
$SUDO usermod -aG adm,systemd-journal "$APP_USER"      # 로그(journalctl) 보기 권한
# 이 계정에는 '앱 재시작'만 비밀번호 없이 허용 (자동 배포용, 그 외 관리자 권한 없음)
echo "$APP_USER ALL=(root) NOPASSWD: /usr/bin/systemctl restart suseongbo, /usr/bin/systemctl is-active suseongbo" \
  | $SUDO tee /etc/sudoers.d/suseongbo >/dev/null
$SUDO chmod 440 /etc/sudoers.d/suseongbo
$SUDO visudo -cf /etc/sudoers.d/suseongbo >/dev/null

echo "== 2. 기본 프로그램 (Nginx, HTTPS 인증서 도구, Git, 무차별 로그인 차단)"
$SUDO apt-get update -y
# IPv6 가 꺼진 서버(NCP 등)는 Nginx 기본 설정의 [::]:80 때문에 설치가 실패 → IPv6 줄 제거 후 마무리
if ! $SUDO apt-get install -y nginx certbot python3-certbot-nginx git curl ca-certificates gnupg fail2ban; then
  if [ ! -e /proc/net/if_inet6 ] && [ -f /etc/nginx/sites-available/default ]; then
    echo "IPv6 미지원 서버 → Nginx 기본 설정에서 IPv6 제거 후 재시도"
    $SUDO sed -i '/listen \[::\]/d' /etc/nginx/sites-available/default
    $SUDO dpkg --configure -a
    $SUDO apt-get install -y nginx certbot python3-certbot-nginx git curl ca-certificates gnupg fail2ban
  else
    exit 1
  fi
fi
[ "$LITE" = 1 ] || $SUDO apt-get install -y maven
$SUDO systemctl enable --now fail2ban   # SSH 비밀번호 대입 공격 IP 자동 차단

echo "== 3. Java 25"
if apt-cache show openjdk-25-jdk-headless >/dev/null 2>&1; then
  # 소형 서버는 실행만 하므로 JRE(더 작음), 빌드까지 하는 서버는 JDK
  if [ "$LITE" = 1 ]; then $SUDO apt-get install -y openjdk-25-jre-headless; else $SUDO apt-get install -y openjdk-25-jdk-headless; fi
else
  # 기본 저장소에 없으면 Eclipse Temurin(Adoptium) 공식 저장소에서 설치
  $SUDO install -d -m 0755 /etc/apt/keyrings
  curl -fsSL https://packages.adoptium.net/artifactory/api/gpg/key/public | $SUDO tee /etc/apt/keyrings/adoptium.asc >/dev/null
  echo "deb [signed-by=/etc/apt/keyrings/adoptium.asc] https://packages.adoptium.net/artifactory/deb $VERSION_CODENAME main" \
    | $SUDO tee /etc/apt/sources.list.d/adoptium.list >/dev/null
  $SUDO apt-get update -y
  if [ "$LITE" = 1 ]; then $SUDO apt-get install -y temurin-25-jre; else $SUDO apt-get install -y temurin-25-jdk; fi
fi
# Maven 이 Java 21 을 같이 깔 수 있으므로 기본 java/javac 를 25 로 고정
for t in java javac; do
  p=$(update-alternatives --list "$t" 2>/dev/null | grep -E -- '-25|temurin-25' | head -1 || true)
  [ -n "$p" ] && $SUDO update-alternatives --set "$t" "$p"
done
java -version 2>&1 | grep -m1 ' version '
java -version 2>&1 | grep -m1 ' version ' | grep -q '"25' || { echo "❌ Java 25 설치 실패"; exit 1; }

echo "== 4. Node.js 22 (서버에서 화면 빌드할 때 필요)"
if [ "$LITE" = 1 ]; then
  echo "소형 서버 → 생략 (빌드는 GitHub 자동 배포가 함)"
elif ! node -v 2>/dev/null | grep -qE '^v(2[2-9]|[3-9][0-9])'; then
  if [ "${VERSION_ID%%.*}" -ge 26 ]; then
    $SUDO apt-get install -y nodejs npm
  else
    curl -fsSL https://deb.nodesource.com/setup_22.x | ${SUDO:+$SUDO -E} bash -
    $SUDO apt-get install -y nodejs
  fi
fi
[ "$LITE" = 1 ] || node -v

SWAP=$([ "$LITE" = 1 ] && echo 1G || echo 2G)   # 디스크 10GB 서버는 1GB 만
echo "== 5. 메모리 부족 대비 스왑 $SWAP"
if [ ! -f /swapfile ]; then
  $SUDO fallocate -l "$SWAP" /swapfile && $SUDO chmod 600 /swapfile && $SUDO mkswap /swapfile && $SUDO swapon /swapfile
  echo '/swapfile none swap sw 0 0' | $SUDO tee -a /etc/fstab >/dev/null
fi

echo "== 6. 앱 폴더와 서비스"
$SUDO mkdir -p "$APP_DIR"
$SUDO chown "$APP_USER:$APP_USER" "$APP_DIR"
[ -d "$APP_DIR/src" ] || as_app git clone "$REPO" "$APP_DIR/src"
$SUDO cp "$APP_DIR/src/deploy/suseongbo.service" /etc/systemd/system/
$SUDO cp "$APP_DIR/src/deploy/nginx/ratelimit.conf" /etc/nginx/conf.d/00-ratelimit.conf
$SUDO systemctl daemon-reload
$SUDO systemctl enable suseongbo

$SUDO apt-get clean   # 설치 파일 캐시 삭제 (디스크 확보)

echo ""
echo "✅ 서버 준비 완료 (남은 디스크: $(df -h / | awk 'NR==2 {print $4}'))"
if [ "$LITE" = 1 ]; then
  echo "다음: $APP_DIR/.env 작성 → HTTPS 발급(가이드 5단계) → 자동 배포 설정(가이드 6-A)"
else
  echo "다음: $APP_DIR/.env 작성 → HTTPS 발급(가이드 5단계) → bash $APP_DIR/src/deploy/update.sh"
fi
