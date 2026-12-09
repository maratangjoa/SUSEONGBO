// 수성보 서비스 워커: ① 앱 설치/빠른 실행용 캐시 ② 휴대폰·PC 푸시 알림
const CACHE = 'suseongbo-v3'; // v3: 둥근 앱 아이콘
const DEV_PATHS = ['/@vite', '/@react-refresh', '/src/', '/node_modules/'];

self.addEventListener('install', () => self.skipWaiting());

self.addEventListener('activate', (event) => {
  event.waitUntil(caches.keys().then((keys) => Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k)))));
  self.clients.claim();
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  const url = new URL(request.url);
  if (request.method !== 'GET' || url.origin !== self.location.origin
    || url.pathname.startsWith('/api/') || DEV_PATHS.some((p) => url.pathname.startsWith(p))) {
    return;
  }
  if (request.mode === 'navigate') {
    event.respondWith(fetch(request).then((res) => {
      const copy = res.clone();
      caches.open(CACHE).then((c) => c.put('/index.html', copy));
      return res;
    }).catch(() => caches.match('/index.html')));
    return;
  }
  event.respondWith(caches.match(request).then((hit) => hit || fetch(request).then((res) => {
    if (res.ok) {
      const copy = res.clone();
      caches.open(CACHE).then((c) => c.put(request, copy));
    }
    return res;
  })));
});

// 서버에서 온 푸시 → 알림 표시
self.addEventListener('push', (event) => {
  let data = { title: '수성보', body: '', link: '/' };
  try {
    data = { ...data, ...event.data.json() };
  } catch (e) {
    /* 텍스트 푸시 */
  }
  event.waitUntil(self.registration.showNotification(data.title, {
    body: data.body,
    icon: '/icons/icon-192.png',
    badge: '/icons/badge-96.png',
    data: { link: data.link },
    tag: `${data.title}-${data.link}`,
  }));
});

// 알림 누르면 해당 화면 열기 (이미 열린 창이 있으면 그 창으로)
self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  // 앱 안 주소만 열기 (외부 사이트로 보내는 링크 차단)
  const raw = event.notification.data?.link || '/';
  const link = /^\/(?![\/\\])/.test(raw) ? raw : '/';
  event.waitUntil(self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((list) => {
    const win = list.find((c) => 'focus' in c);
    if (win) {
      win.navigate(link);
      return win.focus();
    }
    return self.clients.openWindow(link);
  }));
});
