import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import useInstall from '../hooks/useInstall';
import Icon from './Icon';
import Logo from './Logo';
import './Tutorial.css';

/** 다른 화면에서 튜토리얼 다시 열기: openTutorial() */
export const openTutorial = () => window.dispatchEvent(new Event('ssb:tutorial'));
const doneKey = (id) => `ssb_tutorial_done_${id}`;

/** 처음 쓰는 회원을 위한 6단계 안내. 로그인 후 한 번 자동으로 열리고, 내 정보에서 다시 볼 수 있다. */
export default function Tutorial() {
  const { member } = useAuth();
  const install = useInstall();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [step, setStep] = useState(0);
  const touchX = useRef(null);

  useEffect(() => {
    if (!member) return undefined;
    let seen = true;
    try {
      seen = localStorage.getItem(doneKey(member.id)) === '1';
    } catch {
      /* 저장소를 못 쓰면 매번 보지 않도록 그냥 넘어감 */
    }
    if (!seen) setOpen(true);
    const show = () => { setStep(0); setOpen(true); };
    window.addEventListener('ssb:tutorial', show);
    return () => window.removeEventListener('ssb:tutorial', show);
  }, [member]);

  const close = () => {
    try {
      localStorage.setItem(doneKey(member.id), '1');
    } catch {
      /* 무시 */
    }
    setOpen(false);
  };

  if (!open || !member) return null;

  const slides = [
    {
      art: <div className="tu-art tu-logo"><Logo size={88} /></div>,
      title: `${member.name}님, 환영해요!`,
      body: <p>수성보 앱 사용법을 <b>1분</b>만에 알려드릴게요.<br />언제든 <b>내 정보 → 사용법 보기</b>에서 다시 볼 수 있어요.</p>,
    },
    {
      art: (
        <div className="tu-art tu-duo">
          <div className="tu-kind off"><b>공식일정</b><small>아무 게임이나</small></div>
          <div className="tu-kind meet"><b>벙</b><small>게임 정해서</small></div>
        </div>
      ),
      title: '모임은 두 가지예요',
      body: (
        <ul>
          <li><b>공식일정</b>: 매일 열려 있어요. 원하는 날·시간만 등록하고 와서 아무 게임이나 해요.</li>
          <li><b>벙(개별일정)</b>: 누구나 열 수 있어요. 게임·인원이 정해져 있고 주최자가 승인해요.</li>
        </ul>
      ),
    },
    {
      art: (
        <div className="tu-art tu-cal">
          <div className="tu-cell today"><span>4</span><i className="off">공 9</i><i className="meet">벙 2</i></div>
          <div className="tu-cell"><span className="ring">6</span><i className="off">공 5</i></div>
        </div>
      ),
      title: '캘린더 보는 법',
      body: (
        <ul>
          <li><span className="tu-badge off">공</span> 그날 공식일정에 오는 사람 수</li>
          <li><span className="tu-badge meet">벙</span> 그날 열린 벙 개수 (따로 세요)</li>
          <li><span className="tu-ring" /> 내가 공식일정에 참여하는 날 · <span className="tu-today" /> 오늘</li>
        </ul>
      ),
    },
    {
      art: <div className="tu-art tu-steps"><span>📅 날짜</span><Icon name="right" size={16} /><span>⏰ 시간</span><Icon name="right" size={16} /><span>🚪 방</span></div>,
      title: '공식일정 참여하기',
      body: (
        <ol>
          <li>캘린더에서 가고 싶은 <b>날짜</b>를 눌러요</li>
          <li><b>'이 날 공식일정 참여하기'</b> → 몇 시부터 몇 시까지</li>
          <li>방이 정해지면 <b>방 번호(20~33번)</b>를 적어 주세요</li>
        </ol>
      ),
    },
    {
      art: <div className="tu-art tu-steps"><span>🙋 신청</span><Icon name="right" size={16} /><span>⏳ 대기</span><Icon name="right" size={16} /><span>✅ 확정</span></div>,
      title: '벙 참여하고 열기',
      body: (
        <ol>
          <li>아래 <b>'벙'</b> 탭에서 고르고 <b>참여 신청</b></li>
          <li>주최자가 승인하면 <b>확정</b>, 알림으로 알려줘요</li>
          <li>직접 열려면 <b>+ 버튼</b> → 게임·시간·인원 입력</li>
        </ol>
      ),
    },
    {
      art: <div className="tu-art tu-bell"><Icon name="bell" size={56} /></div>,
      title: '알림 켜고 시작해요',
      body: (
        <>
          <p>새 벙, 참여 승인, 방 번호 변경을 휴대폰으로 받아보세요. 필요 없는 알림은 종류별로 끌 수 있어요.</p>
          <div className="tu-actions">
            <button className="btn btn-soft" onClick={() => { close(); navigate('/notifications/settings'); }}>
              <Icon name="bell" size={16} /> 알림 설정 열기
            </button>
            {install.canPrompt && (
              <button className="btn btn-ink" onClick={install.prompt}><Icon name="download" size={16} /> 앱 설치</button>
            )}
          </div>
          {install.needsManual && <p className="tiny">아이폰은 Safari 공유(□↑) → 홈 화면에 추가 후 알림을 켤 수 있어요.</p>}
        </>
      ),
    },
  ];

  const last = step === slides.length - 1;
  const s = slides[step];
  const go = (d) => setStep((v) => Math.min(slides.length - 1, Math.max(0, v + d)));

  return (
    <div className="tu-backdrop" role="dialog" aria-modal="true" aria-label="수성보 사용법">
      <div className="tu-card"
        onTouchStart={(e) => { touchX.current = e.touches[0].clientX; }}
        onTouchEnd={(e) => {
          if (touchX.current == null) return;
          const dx = e.changedTouches[0].clientX - touchX.current;
          if (Math.abs(dx) > 50) go(dx < 0 ? 1 : -1);
          touchX.current = null;
        }}>
        <button className="tu-skip" onClick={close}>건너뛰기</button>
        {s.art}
        <h2>{s.title}</h2>
        <div className="tu-body">{s.body}</div>
        <div className="tu-dots" aria-label={`${step + 1} / ${slides.length}`}>
          {slides.map((_, i) => <span key={i} className={i === step ? 'on' : ''} />)}
        </div>
        <div className="tu-nav">
          <button className="btn" onClick={() => go(-1)} disabled={step === 0}>이전</button>
          {last
            ? <button className="btn btn-primary" onClick={close}>시작하기</button>
            : <button className="btn btn-primary" onClick={() => go(1)}>다음</button>}
        </div>
      </div>
    </div>
  );
}
