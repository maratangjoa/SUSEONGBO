import { useEffect, useState } from 'react';
// 한국 시각 기준 지금 날짜·시간 (휴대폰 시간대 설정과 상관없이)
// 서버 규칙과 같음: 지난 시간에는 벙 만들기·참여, 공식일정 참여 등록 불가
export function seoulNow() {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Seoul', year: 'numeric', month: '2-digit', day: '2-digit',
    hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
  }).formatToParts(new Date());
  const get = (t) => parts.find((p) => p.type === t).value;
  return { date: `${get('year')}-${get('month')}-${get('day')}`, time: `${get('hour')}:${get('minute')}` };
}

/** 'YYYY-MM-DD' + 'HH:mm' 이 지금보다 앞인지 */
export function isPast(date, time) {
  const now = seoulNow();
  return date < now.date || (date === now.date && time < now.time);
}

/** 기본 시간: 항상 18:00~22:00 (오늘 이미 지났으면 화면에서 빨간 글씨로 안내) */
export function defaultTimes() {
  return { start: '18:00', end: '22:00' };
}

export const pastMessage = (what) => `이미 지난 시간이에요. ${what}을 지금(${seoulNow().time}) 이후로 골라 주세요.`;

/** 1분마다 다시 그리기용: 화면을 열어 둔 사이에 시간이 지나도 '지난 시간' 표시가 맞게 */
export function useMinuteTick() {
  const [, setTick] = useState(0);
  useEffect(() => {
    const id = setInterval(() => setTick((t) => t + 1), 30000);
    return () => clearInterval(id);
  }, []);
}
