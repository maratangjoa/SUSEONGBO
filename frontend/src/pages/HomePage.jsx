import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import api from '../api/client';
import { formatDate } from '../utils/format';
import CalendarTab from './home/CalendarTab';
import MeetupListTab from './home/MeetupListTab';
import MyScheduleTab from './home/MyScheduleTab';
import MembersTab from './home/MembersTab';
import './HomePage.css';

const TABS = [
  { key: 'calendar', icon: '📅', label: '캘린더' },
  { key: 'open', icon: '🎲', label: '모집 중' },
  { key: 'closed', icon: '✔️', label: '마감 일정' },
  { key: 'mine', icon: '🙋', label: '나의 일정' },
  { key: 'members', icon: '⚙️', label: '회원 관리' },
];

export default function HomePage() {
  const [params, setParams] = useSearchParams();
  const tab = TABS.some((t) => t.key === params.get('tab')) ? params.get('tab') : 'calendar';
  const [summary, setSummary] = useState(null);

  const loadSummary = useCallback(() => {
    api.get('/dashboard').then((r) => setSummary(r.data)).catch(() => {});
  }, []);

  useEffect(loadSummary, [loadSummary]);

  const cards = [
    { icon: '📅', label: '내 최근 참여', value: summary?.lastParticipationDate ? formatDate(summary.lastParticipationDate) : '기록 없음', small: true, tab: 'mine' },
    { icon: '🎲', label: '모집 중인 일정', value: summary?.openCount ?? '-', tab: 'open' },
    { icon: '✔️', label: '모집 마감 일정', value: summary?.closedCount ?? '-', tab: 'closed' },
    { icon: '🙋', label: '나의 일정', value: summary?.myUpcomingCount ?? '-', tab: 'mine' },
  ];

  return (
    <div className="page home">
      <section className="summary-grid">
        {cards.map((c) => (
          <button key={c.label} className="summary-card" onClick={() => setParams({ tab: c.tab })}>
            <span className="summary-icon">{c.icon}</span>
            <span className="summary-text">
              <span className="summary-label">{c.label}</span>
              <span className={c.small ? 'summary-value small' : 'summary-value'}>{c.value}</span>
            </span>
          </button>
        ))}
      </section>

      <nav className="home-tabs">
        {TABS.map((t) => (
          <button key={t.key} className={tab === t.key ? 'active' : ''} onClick={() => setParams({ tab: t.key })}>
            <span className="home-tab-icon">{t.icon}</span>
            <span>{t.label}</span>
          </button>
        ))}
      </nav>

      {tab === 'calendar' && <CalendarTab onChanged={loadSummary} />}
      {tab === 'open' && <MeetupListTab tab="open" />}
      {tab === 'closed' && <MeetupListTab tab="closed" />}
      {tab === 'mine' && <MyScheduleTab />}
      {tab === 'members' && <MembersTab />}
    </div>
  );
}
