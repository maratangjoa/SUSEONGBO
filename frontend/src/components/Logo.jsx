/** 수성보 로고 마크: 주사위 (보드게임 모임) — 블루 테마, 그라데이션 없는 플랫 */
export default function Logo({ size = 36 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 48 48" role="img" aria-label="수성보">
      <rect x="2" y="2" width="44" height="44" rx="13" fill="#34558B" />
      <circle cx="15" cy="15" r="4" fill="#fff" />
      <circle cx="24" cy="24" r="4" fill="#fff" />
      <circle cx="33" cy="33" r="4" fill="#fff" />
      <circle cx="33" cy="15" r="4" fill="#fff" />
      <circle cx="15" cy="33" r="4" fill="#fff" />
    </svg>
  );
}
