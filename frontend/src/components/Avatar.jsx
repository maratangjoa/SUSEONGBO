const COLORS = ['#2f3a8f', '#4fa3c7', '#f07ca0', '#6c7bd9', '#f5a623', '#2ba39b', '#c0446a', '#e07a3f'];

/** 이름 첫 글자 원형 아바타 (이름마다 색 고정) */
export default function Avatar({ name = '?', size = '' }) {
  const code = [...name].reduce((a, c) => (a * 31 + c.charCodeAt(0)) >>> 0, 7);
  return (
    <span className={`avatar ${size}`} style={{ background: COLORS[code % COLORS.length] }}>
      {name.replace('(탈퇴 회원)', '?').charAt(0)}
    </span>
  );
}
