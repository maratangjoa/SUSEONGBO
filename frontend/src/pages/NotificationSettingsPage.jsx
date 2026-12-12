import { useEffect, useState } from 'react';
import api, { errorMessage } from '../api/client';
import Icon from '../components/Icon';
import useInstall from '../hooks/useInstall';
import usePush from '../hooks/usePush';
import './NotificationsPage.css';
import './NotificationSettingsPage.css';

const PUSH_TEXT = {
  loading: '확인 중…',
  on: '이 기기로 알림을 받고 있어요',
  off: '이 기기에서 알림이 꺼져 있어요',
  denied: '브라우저에서 알림이 차단돼 있어요. 사이트 설정에서 알림을 허용해 주세요.',
  'server-off': '서버에 푸시 키가 아직 설정되지 않았어요. (알림함은 정상)',
  'ios-install': '아이폰·아이패드는 먼저 홈 화면에 추가해야 알림을 받을 수 있어요.',
  unsupported: '이 브라우저는 푸시 알림을 지원하지 않아요.',
};

// 화면에 보여줄 순서와 설명 (누가 받는지)
const GROUPS = [
  {
    title: '벙',
    items: [
      ['MEETUP_CREATED', '새 벙이 열렸을 때', '전체 회원'],
      ['MEETUP_UPDATED', '참여한 벙이 바뀌었을 때', '시간·내용·방 번호 변경'],
      ['MEETUP_CANCELED', '참여한 벙이 취소됐을 때', '확정 참여자'],
      ['MEETUP_APPLIED', '내 벙에 참여 신청이 왔을 때', '주최자'],
      ['MEETUP_APPROVED', '참여가 승인됐을 때', '신청자 · 주최자'],
      ['MEETUP_REJECTED', '참여가 거절됐을 때', '신청자 · 주최자'],
      ['MEETUP_REMINDER', '참여한 벙 시작 1시간 전', '확정 참여자'],
    ],
  },
  {
    title: '공식일정',
    items: [
      ['OFFICIAL_JOINED', '누가 공식일정에 참여했을 때', '전체 회원'],
      ['OFFICIAL_UPDATED', '같은 날 시간·방 번호가 바뀌었을 때', '그날 참여자'],
      ['OFFICIAL_CANCELED', '같은 날 누가 참여를 취소했을 때', '그날 참여자'],
      ['OFFICIAL_REMINDER', '내 공식일정 시작 1시간 전', '본인'],
    ],
  },
];

export default function NotificationSettingsPage() {
  const push = usePush();
  const install = useInstall();
  const [settings, setSettings] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/notifications/settings')
      .then((r) => setSettings(Object.fromEntries(r.data.map((s) => [s.type, s.enabled]))))
      .catch((e) => setError(errorMessage(e)));
  }, []);

  // 바로 화면에 반영하고, 실패하면 되돌림
  const toggle = async (type, enabled) => {
    const before = settings;
    setSettings({ ...settings, [type]: enabled });
    setError('');
    try {
      const r = await api.put('/notifications/settings', { type, enabled });
      setSettings(Object.fromEntries(r.data.map((s) => [s.type, s.enabled])));
    } catch (e) {
      setSettings(before);
      setError(errorMessage(e));
    }
  };

  return (
    <>
      <h1 className="page-title">알림 설정</h1>

      <section className="panel push-card">
        <div className="between">
          <div>
            <b>휴대폰 푸시</b>
            <p className="muted">{PUSH_TEXT[push.status]}</p>
          </div>
          {(push.status === 'on' || push.status === 'off') && (
            <label className="switch">
              <input type="checkbox" checked={push.status === 'on'} onChange={(e) => (e.target.checked ? push.enable() : push.disable())} />
              <span />
            </label>
          )}
        </div>
        {push.error && <p className="error">{push.error}</p>}
        {install.canPrompt && (
          <button className="btn btn-ink btn-block" style={{ marginTop: 12 }} onClick={install.prompt}>
            <Icon name="download" size={18} /> 앱으로 설치하기
          </button>
        )}
        {(install.needsManual || push.status === 'ios-install') && (
          <ol className="ios-guide">
            <li>Safari 아래쪽 <b>공유 버튼(□↑)</b>을 눌러요</li>
            <li><b>홈 화면에 추가</b>를 눌러요</li>
            <li>홈 화면의 수성보 아이콘으로 열고 여기서 알림을 켜요</li>
          </ol>
        )}
      </section>

      <p className="setting-help">끈 알림은 알림함에도 쌓이지 않고 푸시도 오지 않아요.</p>
      {error && <p className="error">{error}</p>}
      {!settings && !error && <div className="loading">불러오는 중…</div>}

      {settings && GROUPS.map((g) => (
        <section key={g.title} className="panel setting-group">
          <h2>{g.title}</h2>
          {g.items.map(([type, label, who]) => (
            <div key={type} className="setting-row">
              <div>
                <b>{label}</b>
                <small>{who}</small>
              </div>
              <label className="switch">
                <input type="checkbox" checked={settings[type] !== false} onChange={(e) => toggle(type, e.target.checked)} />
                <span />
              </label>
            </div>
          ))}
        </section>
      ))}

      {settings && (
        <section className="panel setting-group">
          <h2>공지</h2>
          <div className="setting-row locked">
            <div>
              <b>방장·부방장 공지 알림</b>
              <small>전체 회원 · 중요한 안내라 끌 수 없어요</small>
            </div>
            <Icon name="lock" size={18} />
          </div>
        </section>
      )}
    </>
  );
}
