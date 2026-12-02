import { useCallback, useEffect, useState } from 'react';
import api, { errorMessage } from '../api/client';
import { isIOS, isStandalone } from './useInstall';

const toKey = (base64) => {
  const pad = '='.repeat((4 - (base64.length % 4)) % 4);
  const raw = atob((base64 + pad).replace(/-/g, '+').replace(/_/g, '/'));
  return Uint8Array.from([...raw].map((c) => c.charCodeAt(0)));
};

/**
 * 이 기기 휴대폰 푸시 상태와 켜기/끄기
 * status: unsupported | ios-install | server-off | denied | off | on
 */
export default function usePush() {
  const [status, setStatus] = useState('loading');
  const [config, setConfig] = useState(null);
  const [error, setError] = useState('');

  const refresh = useCallback(async () => {
    if (!('serviceWorker' in navigator) || !('PushManager' in window) || !('Notification' in window)) {
      setStatus(isIOS() && !isStandalone() ? 'ios-install' : 'unsupported');
      return;
    }
    try {
      const { data } = await api.get('/push/config');
      setConfig(data);
      if (!data.enabled) return setStatus('server-off');
      if (Notification.permission === 'denied') return setStatus('denied');
      const reg = await navigator.serviceWorker.ready;
      const sub = await reg.pushManager.getSubscription();
      setStatus(sub ? 'on' : 'off');
    } catch (e) {
      setError(errorMessage(e));
      setStatus('unsupported');
    }
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  const enable = async () => {
    setError('');
    try {
      const permission = await Notification.requestPermission();
      if (permission !== 'granted') return setStatus('denied');
      const reg = await navigator.serviceWorker.ready;
      const sub = await reg.pushManager.subscribe({
        userVisibleOnly: true,
        applicationServerKey: toKey(config.publicKey),
      });
      await api.post('/push/subscribe', sub.toJSON());
      setStatus('on');
    } catch (e) {
      setError(e?.response ? errorMessage(e) : '알림을 켜지 못했어요. 브라우저 설정을 확인해 주세요.');
    }
  };

  const disable = async () => {
    const reg = await navigator.serviceWorker.ready;
    const sub = await reg.pushManager.getSubscription();
    if (sub) {
      await api.delete('/push/subscribe', { data: { endpoint: sub.endpoint } }).catch(() => {});
      await sub.unsubscribe();
    }
    setStatus('off');
  };

  return { status, error, enable, disable, devices: config?.myDevices ?? 0 };
}
