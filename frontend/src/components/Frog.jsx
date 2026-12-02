/**
 * 수성보 개구리 캐릭터 (수성보 전용 오리지널 디자인)
 * mood: happy | wink | sleepy
 */
export default function Frog({ size = 96, mood = 'happy', dice = true }) {
  const ink = '#1c2b24';
  return (
    <svg width={size} height={size * 0.92} viewBox="0 0 120 110" role="img" aria-label="수성보 개구리">
      {/* 몸·머리 */}
      <ellipse cx="60" cy="70" rx="48" ry="36" fill="#3baa5c" />
      <circle cx="34" cy="36" r="20" fill="#3baa5c" />
      <circle cx="86" cy="36" r="20" fill="#3baa5c" />
      <ellipse cx="60" cy="86" rx="30" ry="16" fill="#8fd39f" opacity="0.55" />
      {/* 눈 */}
      <circle cx="34" cy="36" r="13" fill="#fff" />
      {mood === 'sleepy' ? (
        <path d="M26 38q8 6 16 0" stroke={ink} strokeWidth="3.5" fill="none" strokeLinecap="round" />
      ) : (
        <>
          <circle cx="37" cy="38" r="6.5" fill={ink} />
          <circle cx="39.5" cy="35.5" r="2" fill="#fff" />
        </>
      )}
      <circle cx="86" cy="36" r="13" fill="#fff" />
      {mood === 'happy' ? (
        <>
          <circle cx="83" cy="38" r="6.5" fill={ink} />
          <circle cx="85.5" cy="35.5" r="2" fill="#fff" />
        </>
      ) : (
        <path d="M78 38q8 6 16 0" stroke={ink} strokeWidth="3.5" fill="none" strokeLinecap="round" />
      )}
      {/* 볼·입 */}
      <ellipse cx="28" cy="72" rx="7" ry="4.5" fill="#f07ca0" opacity="0.75" />
      <ellipse cx="92" cy="72" rx="7" ry="4.5" fill="#f07ca0" opacity="0.75" />
      <path d="M44 70q16 15 32 0" stroke={ink} strokeWidth="3.5" fill="none" strokeLinecap="round" />
      {/* 머리 위 주사위 */}
      {dice && (
        <g transform="rotate(-12 60 14)">
          <rect x="50" y="4" width="20" height="20" rx="5" fill="#ffe7a3" stroke={ink} strokeWidth="2.5" />
          <circle cx="55.5" cy="9.5" r="1.8" fill={ink} />
          <circle cx="60" cy="14" r="1.8" fill={ink} />
          <circle cx="64.5" cy="18.5" r="1.8" fill={ink} />
        </g>
      )}
    </svg>
  );
}
