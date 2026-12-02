import { useEffect, useState } from 'react';
import api from '../api/client';

/** 안 읽은 알림 수 (1분마다, 화면으로 돌아올 때, 'ssb:unread' 이벤트 때 갱신) */
export default function useUnread(enabled) {
  const [count, setCount] = useState(0);
  useEffect(() => {
    if (!enabled) return undefined;
    const load = () => api.get('/notifications/unread-count').then((r) => setCount(r.data.count)).catch(() => {});
    load();
    const timer = setInterval(load, 60_000);
    const onVisible = () => document.visibilityState === 'visible' && load();
    document.addEventListener('visibilitychange', onVisible);
    window.addEventListener('ssb:unread', load);
    return () => {
      clearInterval(timer);
      document.removeEventListener('visibilitychange', onVisible);
      window.removeEventListener('ssb:unread', load);
    };
  }, [enabled]);
  return count;
}
