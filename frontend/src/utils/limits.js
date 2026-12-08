// 입력 글자 수 제한 (서버 검사와 같은 값). 화면에서 먼저 막고, 서버에서 한 번 더 막는다.
export const LIMIT = {
  email: 100,
  password: 72,
  name: 8, // 닉네임 (모임에서 쓸 이름)
  birthYear2: 2,
  code: 6,
  bio: 50,
  title: 30, // 벙 제목
  gm: 8,
  description: 2000,
  noticeTitle: 40,
  noticeContent: 5000,
  guestName: 8,
  room: 6,
  broadcastTitle: 60,
  broadcastBody: 200,
  search: 30,
  reason: 100,
  gameName: 30,
  noteTitle: 40,
  noteContent: 1000,
};
