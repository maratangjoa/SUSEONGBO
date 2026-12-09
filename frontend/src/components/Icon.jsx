/** 수성보 전용 단순 선 아이콘 (24x24) */
const P = {
  home: <path d="M3 11l9-8 9 8v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z" />,
  calendar: (
    <>
      <rect x="3" y="5" width="18" height="16" rx="3" />
      <path d="M3 10h18M8 3v4M16 3v4" />
    </>
  ),
  dice: (
    <>
      <rect x="4" y="4" width="16" height="16" rx="4" />
      <circle cx="9" cy="9" r="1.2" fill="currentColor" />
      <circle cx="15" cy="15" r="1.2" fill="currentColor" />
      <circle cx="15" cy="9" r="1.2" fill="currentColor" />
      <circle cx="9" cy="15" r="1.2" fill="currentColor" />
    </>
  ),
  bell: <path d="M6 16v-5a6 6 0 1 1 12 0v5l2 2H4zM10 20a2 2 0 0 0 4 0" />,
  user: (
    <>
      <circle cx="12" cy="8" r="4" />
      <path d="M4 21c0-4 4-6 8-6s8 2 8 6" />
    </>
  ),
  users: (
    <>
      <circle cx="9" cy="8" r="3.5" />
      <path d="M2.5 20c0-3.5 3-5.5 6.5-5.5s6.5 2 6.5 5.5M16 4.6a3.5 3.5 0 0 1 0 6.8M17.5 14.6c2.4.6 4 2.4 4 5.4" />
    </>
  ),
  shield: <path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z" />,
  plus: <path d="M12 5v14M5 12h14" />,
  left: <path d="M15 18l-6-6 6-6" />,
  right: <path d="M9 6l6 6-6 6" />,
  clock: (
    <>
      <circle cx="12" cy="12" r="9" />
      <path d="M12 7v5l3 2" />
    </>
  ),
  pin: (
    <>
      <path d="M12 21s-7-6.2-7-11.5a7 7 0 0 1 14 0C19 14.8 12 21 12 21z" />
      <circle cx="12" cy="9.5" r="2.5" />
    </>
  ),
  door: <path d="M6 21V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v17M3 21h18M14 12h.01" />,
  check: <path d="M5 12l5 5 9-10" />,
  x: <path d="M6 6l12 12M18 6L6 18" />,
  megaphone: <path d="M3 10v4h3l8 5V5L6 10zM18 9a4 4 0 0 1 0 6" />,
  download: <path d="M12 4v11M7 10l5 5 5-5M5 20h14" />,
  edit: <path d="M4 20h4L19 9l-4-4L4 16zM13.5 6.5l4 4" />,
  trash: <path d="M5 7h14M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3" />,
  crown: <path d="M3 8l4.5 4L12 5l4.5 7L21 8l-2 11H5z" />,
  info: (<><circle cx="12" cy="12" r="9" /><path d="M12 11v5M12 8h.01" /></>),
  history: (<><path d="M3.5 12a8.5 8.5 0 1 0 2.5-6M3 4v4h4" /><path d="M12 8v4l3 2" /></>),
  chart: <path d="M4 20V11M10 20V5M16 20v-6M3 20h18" />,
  lock: (
    <>
      <rect x="5" y="11" width="14" height="10" rx="2" />
      <path d="M8 11V8a4 4 0 0 1 8 0v3" />
    </>
  ),
  doc: <path d="M6 3h9l4 4v14H6zM14 3v5h5M9 13h6M9 17h6" />,
  logout: <path d="M14 4h5v16h-5M10 8l-4 4 4 4M6 12h11" />,
  more: (
    <>
      <circle cx="5" cy="12" r="1.5" fill="currentColor" />
      <circle cx="12" cy="12" r="1.5" fill="currentColor" />
      <circle cx="19" cy="12" r="1.5" fill="currentColor" />
    </>
  ),
  bars: <path d="M4 7h16M4 12h10M4 17h13" />,
  key: (
    <>
      <circle cx="8" cy="15" r="4" />
      <path d="M11 12l9-9M17 6l3 3M15 8l2 2" />
    </>
  ),
  mail: (<><rect x="3" y="5" width="18" height="14" rx="2" /><path d="M3.5 6.5L12 13l8.5-6.5" /></>),
  // ── 장르 아이콘 (이모지 대신 쓰는 선 아이콘) ──
  g_strategy: (<><circle cx="12" cy="6.5" r="2.8" /><path d="M9.5 12.5h5M8 21l1.5-8.5h5L16 21M7 21h10" /></>),
  g_party: (<><path d="M4 20l5-13 8 8z" /><path d="M14 3v2.5M19.5 8.5H22M17 5.5l1.8-1.8" /></>),
  g_mafia: (<><path d="M3 16.5h18M6.5 16.5L8 8h8l1.5 8.5M7.4 12.5h9.2" /></>),
  g_murder: (<><circle cx="10" cy="10" r="6" /><path d="M14.5 14.5L20 20" /></>),
  g_deduction: (<><circle cx="12" cy="12" r="9" /><path d="M9.6 9.5a2.5 2.5 0 1 1 3.4 2.3c-.6.3-1 .8-1 1.5v.6M12 16.8v.2" /></>),
  g_trick_taking: (<><rect x="4" y="5" width="10" height="14" rx="2" /><path d="M14 7.5l4.8 1.3-3 11.6-4.6-1.2" /></>),
  g_climbing: (<path d="M3 20h5v-5h5v-5h5V5h3" />),
  g_dexterity: (<><rect x="4.5" y="15" width="15" height="5" rx="1" /><rect x="7" y="9" width="10" height="5" rx="1" /><rect x="9.5" y="3" width="5" height="5" rx="1" /></>),
  g_engine_building: (<><circle cx="12" cy="12" r="3" /><circle cx="12" cy="12" r="7" /><path d="M12 2v3M12 19v3M2 12h3M19 12h3" /></>),
  g_roll_write: (<><path d="M4 20l1-5L15 5l4 4L9 19z" /><path d="M13 7l4 4" /></>),
  g_coop: (<><circle cx="9" cy="12" r="5" /><circle cx="15" cy="12" r="5" /></>),
  g_set_collection: (<><rect x="4" y="4" width="7" height="7" rx="1.5" /><rect x="13" y="4" width="7" height="7" rx="1.5" /><rect x="4" y="13" width="7" height="7" rx="1.5" /><rect x="13" y="13" width="7" height="7" rx="1.5" /></>),
  g_drafting: (<><rect x="4" y="3" width="10" height="14" rx="2" /><path d="M19 9v11M16 17l3 3 3-3" /></>),
  g_tile_placement: (<path d="M12 3l7.5 4.3v8.4L12 20l-7.5-4.3V7.3z" />),
  g_auction: (<><path d="M3 12V4h8l10 10-8 8z" /><circle cx="7.5" cy="8.5" r="1.4" /></>),
  g_deck_building: (<><rect x="8" y="3" width="12" height="15" rx="2" /><path d="M4.5 7v12a2 2 0 0 0 2 2H16" /></>),
  g_mystery: (<><circle cx="7.5" cy="12" r="4" /><path d="M11.5 12H21M18 12v3M21 12v2.5" /></>),
  g_dungeon_crawler: (<><path d="M14 4h6v6L9.5 20.5l-6-6z" /><path d="M6 12l6 6" /></>),
};

export default function Icon({ name, size = 22, stroke = 2, className = '' }) {
  return (
    <svg className={className} width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor"
      strokeWidth={stroke} strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      {P[name]}
    </svg>
  );
}
