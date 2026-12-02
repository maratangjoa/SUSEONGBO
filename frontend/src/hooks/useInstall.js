import { useEffect, useState } from 'react';

// 크롬이 "앱 설치" 가능하다고 알려주는 이벤트를 앱 전체에서 한 번만 받아 둠
let deferred = null;
const listeners = new Set();
if (typeof window !== 'undefined') {
  window.addEventListener('beforeinstallprompt', (e) => {
    e.preventDefault();
    deferred = e;
    listeners.forEach((fn) => fn());
  });
  window.addEventListener('appinstalled', () => {
    deferred = null;
    listeners.forEach((fn) => fn());
  });
}

export const isStandalone = () =>
  window.matchMedia?.('(display-mode: standalone)').matches || window.navigator.standalone === true;

export const isIOS = () => /iphone|ipad|ipod/i.test(navigator.userAgent) ||
  (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);

/**
 * 앱 설치 상태
 * - canPrompt: 크롬/엣지/안드로이드에서 버튼 한 번으로 설치 가능
 * - needsManual: 아이폰·아이패드 사파리 → 공유 → 홈 화면에 추가 안내 필요
 */
export default function useInstall() {
  const [, force] = useState(0);
  useEffect(() => {
    const fn = () => force((n) => n + 1);
    listeners.add(fn);
    return () => listeners.delete(fn);
  }, []);

  const installed = isStandalone();
  return {
    installed,
    canPrompt: !installed && Boolean(deferred),
    needsManual: !installed && !deferred && isIOS(),
    prompt: async () => {
      if (!deferred) return false;
      deferred.prompt();
      const { outcome } = await deferred.userChoice;
      deferred = null;
      force((n) => n + 1);
      return outcome === 'accepted';
    },
  };
}
