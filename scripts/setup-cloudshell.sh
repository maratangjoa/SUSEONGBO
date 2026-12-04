#!/usr/bin/env bash
# Google Cloud Shell 개발환경 준비 (Java 25)
# 사용: bash scripts/setup-cloudshell.sh
# - 이미 Java 25면 아무것도 안 함 (여러 번 실행해도 안전)
# - SDKMAN 은 $HOME 에 설치되므로 Cloud Shell 을 다시 열어도 유지됨
set -euo pipefail

want=25

current_major() {
  java -version 2>&1 | awk -F'"' '/version/ {split($2,v,"."); print v[1]; exit}'
}

if command -v java >/dev/null 2>&1 && [ "$(current_major)" = "$want" ]; then
  echo "✅ 이미 Java $want 입니다:"
  java -version
  exit 0
fi

# 1) SDKMAN 설치 (없을 때만)
if [ ! -s "$HOME/.sdkman/bin/sdkman-init.sh" ]; then
  echo "▶ SDKMAN 설치 중..."
  curl -s "https://get.sdkman.io?rcupdate=true" | bash
fi

# SDKMAN 스크립트는 set -u 와 충돌하므로 잠시 해제
set +u
# shellcheck disable=SC1091
source "$HOME/.sdkman/bin/sdkman-init.sh"

# 2) Temurin 25 최신 버전 찾기
ver=$(sdk list java | grep -oE "${want}(\.[0-9]+)*-tem" | sort -V | tail -1)
if [ -z "$ver" ]; then
  echo "❌ Temurin $want 를 찾지 못했습니다. 'sdk list java' 로 확인하세요."
  exit 1
fi

# 3) 설치 + 기본값 지정
echo "▶ Java $ver 설치 중..."
sdk install java "$ver" < /dev/null || true
sdk default java "$ver"
set -u

echo
echo "✅ 완료:"
java -version
echo
echo "👉 이 터미널에 바로 적용하려면:  source ~/.sdkman/bin/sdkman-init.sh"
echo "   (새로 연 터미널은 자동 적용)"
