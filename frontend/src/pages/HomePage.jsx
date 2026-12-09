import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api from '../api/client';
import { useAuth } from '../auth/AuthContext';
import Icon from '../components/Icon';
import MeetupCard from '../components/MeetupCard';
import useInstall from '../hooks/useInstall';
import { dateParts, formatShortDate, timeRange, todayIso } from '../utils/format';
import './HomePage.css';

export default function HomePage() {
  const { member, isManager } = useAuth();
  const install = useInstall();
  const [stats, setStats] = useState(null);
  const [mine, setMine] = useState([]);
  const [open, setOpen] = useState(null);
  const [notice, setNotice] = useState(null);

  useEffect(() => {
    api.get('/me/stats').then((r) => setStats(r.data)).catch(() => {});
    api.get('/me/schedules').then((r) => setMine(r.data.filter((i) => i.date >= todayIso()).slice(0, 6))).catch(() => {});
    api.get('/meetups', { params: { tab: 'open', sort: 'date' } }).then((r) => setOpen(r.data)).catch(() => setOpen([]));
    api.get('/notices', { params: { category: 'NOTICE' } }).then((r) => setNotice(r.data.find((n) => n.pinned) || null)).catch(() => {});
  }, []);

  return (
    <>
      <section className="hello">
        <div>
          <p className="hello-day">{formatShortDate(todayIso())}</p>
          <h1>안녕하세요,<br />{member.name}님!</h1>
          <div className="hello-stats">
            <span><Icon name="calendar" size={15} /><b>{stats?.thisMonthCount ?? '-'}</b>회 이번 달</span>
            <span><Icon name="history" size={15} />마지막 {stats?.lastParticipationDate ? formatShortDate(stats.lastParticipationDate) : '기록 없음'}</span>
          </div>
        </div>
        <span className="hello-icon" aria-hidden="true"><Icon name="calendar" size={72} stroke={1.6} /></span>
      </section>

      {!install.installed && (
        <Link to="/notifications" className="setup">
          <Icon name="download" />
          <span><b>앱으로 설치하고 알림 받기</b><small>새 벙과 내 일정 소식을 휴대폰으로 바로 받아요</small></span>
          <Icon name="right" size={18} />
        </Link>
      )}

      {notice && (
        <Link to={`/notices/${notice.id}`} className="notice-banner">
          <Icon name="megaphone" size={20} /><span>{notice.title}</span>
        </Link>
      )}

      <div className="section-head"><h2>다가오는 내 일정</h2><Link to="/me/schedules">전체보기<Icon name="right" size={14} /></Link></div>
      {mine.length === 0 ? (
        <div className="panel empty"><span className="empty-icon"><Icon name="info" size={22} /></span><b>예정된 일정이 없어요.</b><small>벙에 참여해 볼까요?</small></div>
      ) : (
        <div className="upcoming panel">
          {mine.map((i) => {
            const p = dateParts(i.date);
            return (
              <Link key={`${i.kind}${i.id}`} to={i.kind === 'MEETUP' ? `/meetups/${i.id}` : `/calendar?date=${i.date}`}
                className={`up-card ${i.kind === 'OFFICIAL' ? 'official' : ''}`}>
                <span className="up-date">{p.m}.{p.d} ({p.w})</span>
                <b>{i.title}</b>
                <small>{timeRange(i.startTime, i.endTime)}</small>
                <span className="up-tags">
                  <span className="tag">{i.kind === 'OFFICIAL' ? '공식일정' : '벙'}</span>
                  {i.hosted && <span className="tag water">주최</span>}
                  {i.pending && <span className="tag accent">승인 대기</span>}
                </span>
              </Link>
            );
          })}
        </div>
      )}

      <div className="section-head"><h2>모집 중인 벙</h2><Link to="/meetups">전체보기<Icon name="right" size={14} /></Link></div>
      <div className="stack">
        {open === null && <div className="loading">불러오는 중…</div>}
        {open?.length === 0 && <div className="panel empty"><span className="empty-icon"><Icon name="info" size={22} /></span><b>열린 벙이 없어요.</b><small>첫 벙을 열어보세요!</small></div>}
        {open?.slice(0, 3).map((m) => <MeetupCard key={m.id} meetup={m} />)}
      </div>

      <div className="section-head"><h2>바로가기</h2></div>
      <div className="quick">
        <Link to="/notices"><Icon name="megaphone" /><span>공지</span></Link>
        <Link to="/members"><Icon name="users" /><span>회원 명단</span></Link>
        <Link to="/meetups/new"><Icon name="plus" /><span>벙 만들기</span></Link>
        {isManager ? <Link to="/admin"><Icon name="shield" /><span>관리자</span></Link>
          : <Link to="/calendar"><Icon name="calendar" /><span>캘린더</span></Link>}
      </div>
    </>
  );
}
