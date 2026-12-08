import './ContactInfo.css';

/** 문의하기 & 버그 제보 연락처 (바뀌면 여기만 고치면 돼요) */
export const CONTACT = {
  kakaoName: '린아/02/여',
  openChat: 'https://open.kakao.com/o/szY6Jw0i',
};

export default function ContactInfo({ compact = false }) {
  return (
    <div className={`contact-info ${compact ? 'compact' : ''}`}>
      {!compact && <b className="contact-title">💬 문의하기 & 버그 제보</b>}
      <ul>
        <li>채팅 목록에서 <b>'{CONTACT.kakaoName}'</b>에게 카톡을 보내주세요.</li>
        <li>또는 아래 오픈프로필로 상담 부탁드립니다.</li>
      </ul>
      <a className="btn btn-block contact-kakao" href={CONTACT.openChat} target="_blank" rel="noopener noreferrer">
        카카오톡 오픈프로필 열기
      </a>
      {!compact && <p className="tiny">버그는 어떤 화면에서 무엇을 눌렀는지와 화면 캡처를 함께 보내주시면 빨리 고칠 수 있어요.</p>}
    </div>
  );
}
