const DAYS = ['일', '월', '화', '수', '목', '금', '토'];

/** 'YYYY-MM-DD' 를 시간대 영향 없이 Date 로 */
export const parseDate = (s) => {
  const [y, m, d] = s.split('-').map(Number);
  return new Date(y, m - 1, d);
};

export const toIsoDate = (date) =>
  `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;

export const todayIso = () => toIsoDate(new Date());

/** 2026년 11월 21일 (토) */
export const formatDate = (s) => {
  if (!s) return '-';
  const d = parseDate(s);
  return `${d.getFullYear()}년 ${d.getMonth() + 1}월 ${d.getDate()}일 (${DAYS[d.getDay()]})`;
};

/** 11월 21일 (토) */
export const formatShortDate = (s) => {
  const d = parseDate(s);
  return `${d.getMonth() + 1}월 ${d.getDate()}일 (${DAYS[d.getDay()]})`;
};

/** '14:00:00' -> '14:00', 23:59 는 24:00 으로 표시 */
export const formatTime = (t) => {
  if (!t) return '';
  const hm = t.slice(0, 5);
  return hm === '23:59' ? '24:00' : hm;
};

export const timeRange = (a, b) => `${formatTime(a)} ~ ${formatTime(b)}`;

/** 분 단위로 */
export const toMinutes = (t) => {
  const [h, m] = t.split(':').map(Number);
  return h * 60 + m;
};

/** 다혜/91/여 */
export const personLabel = (p) => {
  if (!p) return '';
  const parts = [p.name];
  if (p.birthYear) parts.push(String(p.birthYear).slice(2));
  if (p.gender) parts.push(p.gender === 'M' ? '남' : '여');
  return parts.join('/');
};

/** 연 나이 (올해 - 출생연도) */
/** 한국 나이 (올해 - 출생연도 + 1) */
export const ageOf = (birthYear) => (birthYear ? new Date().getFullYear() - birthYear + 1 : '-');

/** 출석 기한까지 남은 일수 (오늘이 기한이면 0, 지나면 음수) */
export const daysUntil = (iso) => {
  if (!iso) return null;
  const [y, m, d] = iso.split('-').map(Number);
  const t = new Date();
  return Math.round((Date.UTC(y, m - 1, d) - Date.UTC(t.getFullYear(), t.getMonth(), t.getDate())) / 86400000);
};

/** 출석 기한 색: 7일 이하 빨강, 14일 이하 주황 */
export const deadlineTone = (left) => (left == null ? '' : left <= 7 ? 'danger' : left <= 14 ? 'orange' : 'primary');

export const ROLE_LABEL = { OWNER: '방장', MANAGER: '부방장', MEMBER: '회원' };

export const CATEGORY_OPTIONS = [
  { value: 'STRATEGY', label: '전략' },
  { value: 'PARTY', label: '파티' },
  { value: 'MAFIA', label: '마피아' },
  { value: 'MURDER', label: '머더미스터리' },
  { value: 'COMPETITION', label: '대회' },
  { value: 'ETC', label: '기타' },
];

/** 선호 게임 장르 18종 (서버에는 코드로 저장) */
export const GAME_OPTIONS = [
  { code: 'STRATEGY', label: '전략' },
  { code: 'PARTY', label: '파티' },
  { code: 'MAFIA', label: '마피아' },
  { code: 'MURDER', label: '머더미스터리' },
  { code: 'DEDUCTION', label: '디덕션' },
  { code: 'TRICK_TAKING', label: '트릭테이킹' },
  { code: 'CLIMBING', label: '클라이밍' },
  { code: 'DEXTERITY', label: '덱스터리티' },
  { code: 'ENGINE_BUILDING', label: '엔진빌딩' },
  { code: 'ROLL_WRITE', label: '롤앤라이트' },
  { code: 'COOP', label: '협력' },
  { code: 'SET_COLLECTION', label: '셋 컬렉션' },
  { code: 'DRAFTING', label: '드래프팅' },
  { code: 'TILE_PLACEMENT', label: '타일놓기' },
  { code: 'AUCTION', label: '경매/입찰' },
  { code: 'DECK_BUILDING', label: '덱빌딩' },
  { code: 'MYSTERY', label: '추리' },
  { code: 'DUNGEON_CRAWLER', label: '던전크롤러' },
];

export const gameLabel = (code) => GAME_OPTIONS.find((g) => g.code === code)?.label || code;

/** 1998 -> '98' (입력칸 표시용) */
export const twoDigitYear = (birthYear) => (birthYear ? String(birthYear).slice(-2) : '');

export const meetupTitle = (m) => `${m.categoryLabel} - ${m.title}${m.gmName ? ` (${m.gmName}GM)` : ''}`;

/** 벙 분류별 색 (CSS 변수) */
export const CATEGORY_COLOR = {
  STRATEGY: 'var(--c-strategy)',
  PARTY: 'var(--c-party)',
  MAFIA: 'var(--c-mafia)',
  MURDER: 'var(--c-murder)',
  COMPETITION: 'var(--c-competition)',
  ETC: 'var(--c-etc)',
};

export const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];

/** '3분 전', '2시간 전', '어제', '11/28' */
export const timeAgo = (iso) => {
  const diff = (Date.now() - new Date(iso).getTime()) / 1000;
  if (diff < 60) return '방금';
  if (diff < 3600) return `${Math.floor(diff / 60)}분 전`;
  if (diff < 86400) return `${Math.floor(diff / 3600)}시간 전`;
  if (diff < 172800) return '어제';
  const d = new Date(iso);
  return `${d.getMonth() + 1}/${d.getDate()}`;
};

/** 날짜 블록용: { m: 12, d: 6, w: '토' } */
export const dateParts = (s) => {
  const d = parseDate(s);
  return { m: d.getMonth() + 1, d: d.getDate(), w: WEEKDAYS[d.getDay()] };
};

/** 방 번호 표시: '3' → '3번 방', 빈 값 → '방 미정' (장소는 항상 같음) */
// 수성보 방 번호: 한 개, 20~33번
export const ROOM_MIN = 20;
export const ROOM_MAX = 33;

/** 입력 확인: "28", "28번" → { room: '28' } / 비었으면 { room: '' } / 잘못되면 { error } */
export const parseRoom = (input) => {
  const v = (input || '').replace(/[번방호\s]/g, '');
  if (!v) return { room: '' };
  if (!/^\d{1,3}$/.test(v)) return { error: '숫자 하나만 입력해 주세요.' };
  const n = Number(v);
  if (n < ROOM_MIN || n > ROOM_MAX) return { error: `${ROOM_MIN}~${ROOM_MAX}번 사이로 입력해 주세요.` };
  return { room: String(n) };
};

/** "28" → "28번 방", 비어 있으면 "방 미정" */
export const roomText = (room) => {
  if (!room || !room.trim()) return '방 미정';
  return /^\d+$/.test(room.trim()) ? `${room.trim()}번 방` : room.trim();
};
