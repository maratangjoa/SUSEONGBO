// 토큰 보관
// - 접근 토큰(30분): 메모리에만 보관 → 새로고침하면 사라지고, 쿠키로 다시 받음
// - 갱신 토큰(로그인 유지): 서버가 HttpOnly 쿠키로 관리 → 자바스크립트가 읽을 수 없어 해킹 스크립트가 훔쳐 갈 수 없음
// - 저장소에는 '로그인한 적 있음' 표시만 남김 (비밀 아님)
const HINT = 'ssb_session';
const SAVED_EMAIL = 'ssb_saved_email';
const SAVED_ID_DAYS = 30;

let accessToken = null;

export const getAccessToken = () => accessToken;
export const setAccessToken = (token) => {
  accessToken = token || null;
};

/** 로그인 성공: 유지면 localStorage(브라우저 닫아도), 아니면 sessionStorage */
export function markLoggedIn(token, keep) {
  setAccessToken(token);
  clearHint();
  (keep ? localStorage : sessionStorage).setItem(HINT, '1');
}

export const hasSessionHint = () => localStorage.getItem(HINT) === '1' || sessionStorage.getItem(HINT) === '1';

function clearHint() {
  localStorage.removeItem(HINT);
  sessionStorage.removeItem(HINT);
}

export function clearTokens() {
  accessToken = null;
  clearHint();
  // 예전 버전이 남긴 토큰 정리
  ['ssb_access', 'ssb_refresh', 'ssb_keep'].forEach((k) => {
    localStorage.removeItem(k);
    sessionStorage.removeItem(k);
  });
}

// ---- 이메일 저장 (30일) ----
export function saveEmail(email) {
  const expires = Date.now() + SAVED_ID_DAYS * 24 * 60 * 60 * 1000;
  localStorage.setItem(SAVED_EMAIL, JSON.stringify({ email, expires }));
}

export function getSavedEmail() {
  localStorage.removeItem('ssb_saved_id'); // 예전 버전(아이디 저장) 정리
  try {
    const saved = JSON.parse(localStorage.getItem(SAVED_EMAIL));
    if (saved && saved.expires > Date.now()) return saved.email;
  } catch {
    /* 무시 */
  }
  localStorage.removeItem(SAVED_EMAIL);
  return '';
}

export const clearSavedEmail = () => localStorage.removeItem(SAVED_EMAIL);
