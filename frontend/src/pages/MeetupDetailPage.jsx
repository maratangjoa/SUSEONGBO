import { useNavigate, useParams } from 'react-router-dom';
import { MeetupDetailView } from '../components/MeetupDetail';

/** 주소로 직접 들어온 경우(나의 일정 등)의 일정 상세 페이지 */
export default function MeetupDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  return (
    <div className="page">
      <button className="back-link" onClick={() => navigate(-1)}>‹ 뒤로</button>
      <div className="card">
        <MeetupDetailView id={id} onDeleted={() => navigate('/?tab=open', { replace: true })} />
      </div>
    </div>
  );
}
