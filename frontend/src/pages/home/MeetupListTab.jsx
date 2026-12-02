import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errorMessage } from '../../api/client';
import MeetupCard from '../../components/MeetupCard';
import './MeetupListTab.css';

/** 모집 중 / 마감 일정 목록 */
export default function MeetupListTab({ tab }) {
  const [list, setList] = useState(null);
  const [error, setError] = useState('');
  const [sort, setSort] = useState('date');
  const [detailed, setDetailed] = useState(true);

  const load = useCallback(() => {
    api
      .get('/meetups', { params: { tab, sort } })
      .then((r) => setList(r.data))
      .catch((e) => setError(errorMessage(e)));
  }, [tab, sort]);

  useEffect(() => {
    setList(null);
    load();
  }, [load]);

  const title = tab === 'open' ? '모집 중인 일정' : '마감된 일정';

  return (
    <section>
      <div className="list-head">
        <h2>
          🎲 {title} <span className="list-count">{list?.length ?? ''}</span>
        </h2>
        <div className="list-tools">
          <button className="btn btn-small" onClick={() => setSort(sort === 'date' ? 'recent' : 'date')}>
            ↕ {sort === 'date' ? (tab === 'open' ? '가까운 순' : '최근 날짜순') : '최신 등록순'}
          </button>
          <button className="btn btn-small" onClick={() => setDetailed(!detailed)}>
            ☰ {detailed ? '간단히' : '상세 보기'}
          </button>
        </div>
      </div>

      {tab === 'open' && (
        <Link to="/meetups/new" className="btn btn-primary btn-block" style={{ marginBottom: 14 }}>
          + 개별 일정 만들기
        </Link>
      )}

      {error && <p className="error-text">{error}</p>}
      {!list && !error && <div className="loading">불러오는 중…</div>}
      {list && list.length === 0 && (
        <div className="empty">{tab === 'open' ? '모집 중인 일정이 없어요. 첫 벙을 열어보세요!' : '마감된 일정이 없어요.'}</div>
      )}
      {list?.map((m) => <MeetupCard key={m.id} meetup={m} detailed={detailed} onChanged={load} />)}
    </section>
  );
}
