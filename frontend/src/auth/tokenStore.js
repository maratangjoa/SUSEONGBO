// 토큰 저장소: '로그인 유지'면 localStorage(30일), 아니면 sessionStorage(브라우저 닫으면 삭제)
const KEEP = 'ssb_keep';
const ACCESS = 'ssb_access';
const REFRESH = 'ssb_refresh';
const SAVED_ID = 'ssb_saved_id';
const SAVED_ID_DAYS = 30;

const currentStore = () => (localStorage.getItem(KEEP) === '1' ? localStorage : sessionStorage);

export function saveTokens({ accessToken, refreshToken }, keep) {
  clearTokens();
  const store = keep ? localStorage : sessionStorage;
  if (keep) localStorage.setItem(KEEP, '1');
  store.setItem(ACCESS, accessToken);
  store.setItem(REFRESH, refreshToken);
}

export function updateTokens({ accessToken, refreshToken }) {
  const store = currentStore();
  store.setItem(ACCESS, accessToken);
  store.setItem(REFRESH, refreshToken);
}

export const getAccessToken = () => currentStore().getItem(ACCESS);
export const getRefreshToken = () => currentStore().getItem(REFRESH);

export function clearTokens() {
  [localStorage, sessionStorage].forEach((s) => {
    s.removeItem(ACCESS);
    s.removeItem(REFRESH);
  });
  localStorage.removeItem(KEEP);
}

// ---- 아이디 저장 (30일) ----
export function saveLoginId(loginId) {
  const expires = Date.now() + SAVED_ID_DAYS * 24 * 60 * 60 * 1000;
  localStorage.setItem(SAVED_ID, JSON.stringify({ loginId, expires }));
}

export function getSavedLoginId() {
  try {
    const saved = JSON.parse(localStorage.getItem(SAVED_ID));
    if (saved && saved.expires > Date.now()) return saved.loginId;
  } catch {
    /* 무시 */
  }
  localStorage.removeItem(SAVED_ID);
  return '';
}

export const clearSavedLoginId = () => localStorage.removeItem(SAVED_ID);
