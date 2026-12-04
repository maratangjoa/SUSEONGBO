# SUSEONGBO — 수성보 (수원 성인 보드게임) v1.5

> 수원 성인 보드게임 모임 전용 웹앱. 크롬·사파리에서 **앱으로 설치(PWA)** 하고 **휴대폰 푸시 알림**을 받을 수 있어요.

## 배포 전 보안 체크리스트
1. `JWT_SECRET` 32자 이상 무작위 값 (기본값 없음, 비우면 서버 시작 안 됨)
2. 메일: `MAIL_ENABLED=true`(기본값) + Gmail 앱 비밀번호. 메일 계정 없이 개발할 때만 false
3. 도메인 `suseongbo.com` → EC2 고정 IP 연결, `deploy/nginx/` 설정 + certbot 으로 HTTPS
4. 배포 서버 `.env` 에 `SERVER_ADDRESS=127.0.0.1` (Nginx 를 거쳐야만 접속)
5. `.env`, VAPID 개인키, DB 비밀번호는 GitHub 에 올리지 않기 (GitHub Secrets 사용)
6. EC2 보안 그룹: 80·443 만 전체 공개, 22(SSH)는 내 IP 만
7. CI 테스트 통과 확인, Dependabot 보안 PR 확인

## 보안 구조 요약
- 접근 토큰(30분)은 메모리에만, 로그인 유지 토큰은 HttpOnly·Secure·SameSite=Strict 쿠키
- 쿠키 요청은 `X-Requested-With` 헤더 필수 (CSRF 이중 방어)
- CSP·HSTS·X-Frame-Options 등 보안 헤더, Nginx 요청 제한 + 서버 요청 횟수 제한
- 아이디 찾기·비밀번호 재설정은 회원이 있든 없든 같은 응답 (회원 정보 노출 방지)
- 푸시 주소는 실제 푸시 서버(구글·애플·모질라·MS)만 허용 (SSRF 방지)

## v1.5 변경
1. **알림 설정**: 알림 → 설정(또는 내 정보 → 알림 설정)에서 알림 종류별 on/off. 끈 알림은 알림함·푸시 모두 안 옴. 방장·부방장 공지는 끌 수 없음
2. **공식일정 참여 알림**: 전체 회원 알림 제거 → 같은 날짜 참여자에게만
3. **API**: `GET /api/notifications/settings`, `PUT /api/notifications/settings` `{type, enabled}`
4. **DB**: `db/migration_v1_5.sql` (notification_settings 테이블)

## v1.4 변경
1. **공식일정**: 방장이 여는 일정이 아니라, 회원 누구나 원하는 날·시간에 참여를 등록하는 자유 모임(아무 게임). 날짜를 고르고 바로 참여
2. **방 번호**: 장소는 항상 같으므로 장소 대신 방 번호, 나중에 수정 가능
3. **캘린더**: 공식일정 인원·벙 개수를 숫자로, 내가 공식일정 참여한 날은 노란 원, 오늘은 빨간 테두리
4. **색상**: 남색(메인) + 노랑(포인트)

## v1.2 새 기능
1. **새 디자인**: 주사위 로고, 하단 고정 탭(홈·캘린더·벙·알림·내 정보), 시간표(시간대별 인원)
2. **앱 설치**: 크롬/엣지/안드로이드는 상단 '앱 설치' 버튼, 아이폰은 공유 → 홈 화면에 추가
3. **알림(알림함 + 휴대폰 푸시)**
   - 벙 등록 → 전체 / 벙 수정 → 참여 확정자 / 벙 삭제 → 참여 확정자
   - 공식일정 참여 등록 → 같은 날짜 참여자(v1.5) / 참여 시간 수정·취소·방 번호 변경 → 같은 날짜 참여자
   - 참여 신청 → 주최자 / 승인·거절 → 신청자(+주최자가 직접 처리하지 않은 경우 주최자)
   - 관리자 전체 알림
4. **관리자 페이지(/admin, 방장·부방장)**: 한눈에(지표·가입 대기·TOP5·장기 미참여), 회원(상태별·부방장 지정·이름 변경·강퇴/해제), 공식 일정, 벙, 알림 보내기

## 휴대폰 푸시 켜는 법 (서버 1회 설정)
1. 아무 PC/Cloud Shell 에서 `npx web-push generate-vapid-keys` 실행
2. 나온 Public/Private Key 를 `backend/.env` 의 `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY` 에 넣기 (개인키는 GitHub 에 올리지 않기)
3. 서버 재시작 → 앱의 **알림** 탭에서 '휴대폰 알림' 스위치 켜기
4. 푸시는 **HTTPS 주소**(배포 후) 또는 localhost 에서만 동작합니다. 아이폰은 iOS 16.4+ 에서 홈 화면에 추가한 앱으로만 받을 수 있어요.


보드게임 모임의 공지 · 공식일정(원하는 시간에 모여 아무 게임이나) · 벙(게임 정해서 모집) · 회원을 관리하는 모바일 웹/앱(PWA)

| 영역 | 기술 |
|---|---|
| 프론트 | React 18 + Vite, React Router, Axios, 일반 CSS 파일 |
| 백엔드 | Java 17, Spring Boot 3.5, Spring Security(JWT), Spring Data JPA |
| DB | Supabase (PostgreSQL) |
| 서버 | AWS |

## 1. 폴더 구성

```
ssb-scheduler/
├─ db/schema.sql          ← Supabase SQL Editor 에 붙여넣고 실행
├─ backend/               ← Spring Boot (포트 8080)
│  ├─ .env.example        ← 환경변수 예시 (복사해서 .env 로)
│  └─ src/main/java/com/ssb/scheduler/
│     ├─ config/  security/  common/
│     ├─ domain/          ← 엔티티 + 리포지토리 (member, auth, notice, official, meetup)
│     ├─ service/         ← 비즈니스 로직
│     └─ web/             ← REST 컨트롤러 + dto
├─ frontend/              ← React (개발 포트 5173, /api 는 8080 으로 프록시)
│  └─ src/ api/ auth/ components/ pages/ styles/ utils/
└─ build-all.sh           ← 배포 방안 A 용 통합 빌드
```

## 2. Supabase 준비

1. supabase.com → New project (Region: Northeast Asia (Seoul) 추천), DB 비밀번호 기록
2. 왼쪽 메뉴 **SQL Editor** → `db/schema.sql` 전체 붙여넣기 → Run
   - 이미 테이블이 있다면 버전에 맞게 `migration_v1_1` → `v1_2` → `v1_3` → `v1_4` → `v1_5` 순서로 실행
3. 상단 **Connect** → **Session pooler** 선택 → 아래처럼 JDBC 형식으로 바꿔 `.env` 에 입력
   - 화면 값: `postgresql://postgres.abcd1234:[PW]@aws-0-ap-northeast-2.pooler.supabase.com:5432/postgres`
   - `DB_URL=jdbc:postgresql://aws-0-ap-northeast-2.pooler.supabase.com:5432/postgres?sslmode=require`
   - `DB_USERNAME=postgres.abcd1234` / `DB_PASSWORD=[PW]`
4. ⚠️ Direct connection(`db.xxx.supabase.co`)은 IPv6 전용이라 Cloud Shell·EC2(IPv4)에서 안 될 수 있음 → Session pooler 사용.
   Transaction pooler(6543)는 JPA 와 맞지 않으니 사용하지 않음.

## 3. 아이패드에서 개발하기

### 방안 A. Google Cloud Shell (무료, 추천)

1. 아이패드 Safari(일반 모드)에서 `https://shell.cloud.google.com` 접속 → 구글 로그인
2. 코드 올리기 (둘 중 하나)
   - GitHub 에 올린 뒤: `git clone https://github.com/내계정/ssb-scheduler.git`
   - 또는 터미널 우측 `⋮` 메뉴 → **Upload** 로 zip 업로드 → `unzip ssb-scheduler.zip`
3. 버전 확인: `java -version` (17 이상), `mvn -v`, `node -v` (18 이상)
4. 백엔드 실행 (터미널 1)
   ```bash
   cd ~/ssb-scheduler/backend
   cp .env.example .env && nano .env      # DB 값, JWT_SECRET 입력 (JWT_SECRET: openssl rand -base64 48)
   set -a; source .env; set +a
   mvn spring-boot:run
   ```
5. 프론트 실행 (터미널 `+` 로 새 탭)
   ```bash
   cd ~/ssb-scheduler/frontend
   npm install
   npm run dev
   ```
6. 오른쪽 위 **웹 미리보기(👁) → 포트 변경 → 5173** → 새 탭에서 앱 확인
7. 편집은 상단 **Open Editor**(VS Code 와 비슷한 웹 편집기)

> 주의: 주 50시간 사용 한도, 120일 미사용 시 홈 폴더 삭제 → **GitHub 에 자주 push** 하세요.
> 메일 설정 전(`MAIL_ENABLED=false`)에는 비밀번호 재설정 인증코드가 **백엔드 터미널 로그**에 찍힙니다.

### 방안 B. GitHub Codespaces

1. 코드를 GitHub 저장소에 올림 → 저장소 화면 **Code → Codespaces → Create**
2. 터미널에서 `java -version` 으로 17 이상인지 확인 (기본 이미지에 Java·Node 포함, 없으면 `.devcontainer` 로 추가) 후 위 4~5번과 동일
3. **PORTS** 탭에서 5173 주소 열기
4. 장점: 아이패드에서 VS Code 사용감이 더 좋음 / 단점: 무료 사용량 초과 시 과금

## 4. 첫 방장 계정 만들기

1. 앱에서 회원가입 (상태: 승인 대기)
2. Supabase SQL Editor 에서 실행
   ```sql
   UPDATE members SET role = 'OWNER', status = 'ACTIVE', approved_at = now() WHERE login_id = '내아이디';
   ```
3. 이후 가입자는 앱의 **회원 관리** 탭에서 승인

## 5. AWS 배포

### 방안 A. EC2 1대 (추천: 가장 단순)

1. `./build-all.sh` → `backend/target/scheduler-1.0.0.jar` (React 화면 포함)
2. EC2 생성: Amazon Linux 2023, t3.micro, 보안그룹 22(SSH, 내 IP) · 80 · 443 허용
3. 서버 준비
   ```bash
   sudo dnf install -y java-17-amazon-corretto nginx
   mkdir -p ~/app   # jar 와 .env 업로드 (scp 또는 GitHub 에서 받아 서버에서 빌드)
   ```
4. 서비스 등록 `/etc/systemd/system/ssb.service`
   ```ini
   [Unit]
   Description=SSB Scheduler
   After=network.target
   [Service]
   User=ec2-user
   WorkingDirectory=/home/ec2-user/app
   EnvironmentFile=/home/ec2-user/app/.env
   ExecStart=/usr/bin/java -Xms256m -Xmx512m -jar /home/ec2-user/app/scheduler-1.0.0.jar
   Restart=always
   [Install]
   WantedBy=multi-user.target
   ```
   `sudo systemctl daemon-reload && sudo systemctl enable --now ssb`
5. Nginx 가 80/443 → 8080 으로 전달 (`/etc/nginx/conf.d/ssb.conf`)
   ```nginx
   server {
       listen 80;
       server_name 내도메인.com;
       location / {
           proxy_pass http://127.0.0.1:8080;
           proxy_set_header Host $host;
           proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
           proxy_set_header X-Forwarded-Proto $scheme;
       }
   }
   ```
6. HTTPS: 도메인 연결 후 certbot(Let's Encrypt) 으로 인증서 발급 — **PWA 설치는 HTTPS 필수**

### 방안 B. S3 + CloudFront(프론트) / Elastic Beanstalk(백엔드)

1. 백엔드: `mvn package` 한 jar 를 Beanstalk(Java 17 Corretto) 에 업로드, 환경변수에 `.env` 값 입력, `CORS_ORIGINS=https://프론트도메인`
2. 프론트: `frontend/.env.production` 에 `VITE_API_BASE=https://api.도메인/api` → `npm run build` → `dist/` 를 S3 업로드 → CloudFront 연결
3. CloudFront 오류 페이지 403/404 → `/index.html` (200) 로 설정 (새로고침 시 화면 유지)

## 6. 휴대폰에 앱처럼 설치 (PWA)

- 아이폰: Safari 로 접속 → 공유 버튼 → **홈 화면에 추가**
- 안드로이드: Chrome 메뉴 → **앱 설치** 또는 **홈 화면에 추가**
- 앱스토어 등록이 필요해지면 Capacitor 로 감싸는 방법을 검토

## 7. 주요 API

| 메서드 | URL | 설명 |
|---|---|---|
| POST | /api/auth/signup · login · refresh · logout | 인증 |
| POST | /api/auth/find-id · password-reset/request · password-reset/confirm | 아이디/비번 찾기 |
| GET/PUT | /api/me, /api/me/password, /api/me/stats, /api/me/schedules | 내 정보 |
| GET | /api/dashboard | 홈 요약 카드 |
| GET | /api/calendar?year=&month= · /api/calendar/{date} · /api/calendar/{date}/timeline | 캘린더·참여 현황 |
| GET | /api/official/{date} | 그날 공식일정 (참여 인원·시간대·방 번호·내 참여) |
| PUT/DELETE | /api/official/{date}/participation | 공식일정 참여 등록·수정·취소 (누구나) |
| PATCH | /api/official/{date}/room | 방 번호 수정 (그날 참여자·방장·부방장) |
| PATCH | /api/meetups/{id}/room | 벙 방 번호 수정 (주최자·방장·부방장) |
| GET/POST/PUT/DELETE | /api/meetups(/{id}), /join, /status | 개별 일정 (참여 신청 = 승인 대기) |
| POST / PATCH | /api/meetups/{id}/guests, /participants/{pid}/approve·reject | 게스트 추가, 참여 승인·거절 |
| GET/PATCH | /api/members, /pending, /{id}/profile, /{id}/approve·reject·ban·role·name | 회원 관리·프로필 보기 |
| DELETE | /api/me | 회원 탈퇴 (비밀번호 확인) |
| GET/POST/PUT/DELETE | /api/notices(/{id}) | 공지 |

## 8. 알려진 제한 / 다음 개선

1. 자정을 넘기는 일정(예: 20:00~02:00)은 미지원 → 23:59 로 입력
2. 이름 칸 표시(빨간 동그라미)는 '본인 수정 불가, 방장만 변경'으로 가정 — 확인 필요
3. 방장 권한 넘기기는 SQL 로 처리
4. 푸시 알림(새 벙 등록 알림 등)은 미구현
