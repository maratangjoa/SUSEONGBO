import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import api, { errorMessage } from '../api/client';
import Frog from '../components/Frog';
import Icon from '../components/Icon';
import MeetupCard from '../components/MeetupCard';
import { CATEGORY_OPTIONS } from '../utils/format';
import './MeetupsPage.css';

export default function MeetupsPage() {
  const [params, setParams] = useSearchParams();
  const tab = params.get('tab') === 'closed' ? 'closed' : 'open';
  const [sort, setSort] = useState('date');
  const [cat, setCat] = useState('ALL');
  const [list, setList] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    setList(null);
    api.get('/meetups', { params: { tab, sort } }).then((r) => setList(r.data)).catch((e) => setError(errorMessage(e)));
  }, [tab, sort]);

  const shown = (list || []).filter((m) => cat === 'ALL' || m.category === cat);

  return (
    <>
      <h1 className="page-title">벙 🎲</h1>
      <div className="segment">
        <button className={tab === 'open' ? 'on' : ''} onClick={() => setParams({})}>모집 중</button>
        <button className={tab === 'closed' ? 'on' : ''} onClick={() => setParams({ tab: 'closed' })}>마감</button>
      </div>
      <div className="filters">
        <div className="filter-cats">
          {[{ value: 'ALL', label: '전체' }, ...CATEGORY_OPTIONS].map((c) => (
            <button key={c.value} className={`chip ${cat === c.value ? 'on' : ''}`} onClick={() => setCat(c.value)}>{c.label}</button>
          ))}
        </div>
        <select className="sort" value={sort} onChange={(e) => setSort(e.target.value)}>
          <option value="date">{tab === 'open' ? '가까운 날짜순' : '최근 날짜순'}</option>
          <option value="recent">새로 올라온 순</option>
        </select>
      </div>

      {error && <p className="error">{error}</p>}
      {!list && !error && <div className="loading">불러오는 중…</div>}
      {list && shown.length === 0 && (
        <div className="panel empty"><Frog size={64} mood="sleepy" dice={false} />
          {tab === 'open' ? '지금 모집 중인 벙이 없어요.' : '마감된 벙이 없어요.'}</div>
      )}
      <div className="stack">{shown.map((m) => <MeetupCard key={m.id} meetup={m} />)}</div>

      <Link to="/meetups/new" className="fab" aria-label="벙 만들기"><Icon name="plus" size={26} stroke={2.6} /></Link>
    </>
  );
}
