/** 수성보 로고 마크: 주사위 (보드게임 모임) */
export default function Logo({ size = 36 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 48 48" role="img" aria-label="수성보">
      <rect x="2" y="2" width="44" height="44" rx="13" fill="#2f3a8f" />
      <rect x="2" y="2" width="44" height="44" rx="13" fill="url(#lg)" opacity="0.35" />
      <defs>
        <linearGradient id="lg" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#fff" />
          <stop offset="1" stopColor="#fff" stopOpacity="0" />
        </linearGradient>
      </defs>
      <circle cx="15" cy="15" r="4" fill="#fff" />
      <circle cx="24" cy="24" r="4" fill="#f5b83d" />
      <circle cx="33" cy="33" r="4" fill="#fff" />
      <circle cx="33" cy="15" r="4" fill="#fff" />
      <circle cx="15" cy="33" r="4" fill="#fff" />
    </svg>
  );
}
