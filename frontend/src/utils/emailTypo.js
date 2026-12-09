// 이메일 도메인 오타 찾기 (예: naver.ocm → naver.com). 서버 EmailTypo.java 와 같은 규칙.
// 자주 쓰는 메일 도메인과 '한 글자'만 다르면 오타로 보고 고친 주소를 돌려줌.
const COMMON = ['naver.com', 'gmail.com', 'daum.net', 'hanmail.net', 'nate.com', 'kakao.com',
  'icloud.com', 'hotmail.com', 'outlook.com', 'yahoo.com'];
// 진짜로 있는 비슷한 도메인은 오타 아님
const REAL = ['mail.com', 'email.com', 'ymail.com', 'live.com', 'msn.com', 'me.com', 'gmx.com', 'naver.co.kr'];

function distance(a, b) {
  if (Math.abs(a.length - b.length) > 1) return 2;
  const d = Array.from({ length: a.length + 1 }, (_, i) => [i, ...Array(b.length).fill(0)]);
  for (let j = 0; j <= b.length; j++) d[0][j] = j;
  for (let i = 1; i <= a.length; i++) {
    for (let j = 1; j <= b.length; j++) {
      const cost = a[i - 1] === b[j - 1] ? 0 : 1;
      d[i][j] = Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost);
      if (i > 1 && j > 1 && a[i - 1] === b[j - 2] && a[i - 2] === b[j - 1]) d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
    }
  }
  return d[a.length][b.length];
}

/** 오타로 보이면 고친 이메일, 아니면 null */
export function suggestEmail(email) {
  const e = (email || '').trim().toLowerCase();
  const at = e.lastIndexOf('@');
  if (at <= 0 || at === e.length - 1) return null;
  const domain = e.slice(at + 1);
  if (COMMON.includes(domain) || REAL.includes(domain)) return null;
  const hit = COMMON.find((c) => distance(domain, c) === 1);
  return hit ? e.slice(0, at + 1) + hit : null;
}
