// 흰 글자와 대비 4.5:1 이상 (블루 테마에 맞춘 차분한 색)
const COLORS = ['#34558B', '#2f6f8f', '#5a4fa0', '#1e7a6d', '#4B5D67', '#8a4b2e', '#3b5f9a', '#7a4f9a'];

/** 이름 첫 글자 원형 아바타 (이름마다 색 고정) */
export default function Avatar({ name = '?', size = '' }) {
  const code = [...name].reduce((a, c) => (a * 31 + c.charCodeAt(0)) >>> 0, 7);
  return (
    <span className={`avatar ${size}`} style={{ background: COLORS[code % COLORS.length] }}>
      {name.replace('(탈퇴 회원)', '?').charAt(0)}
    </span>
  );
}
