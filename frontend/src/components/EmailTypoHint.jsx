import { suggestEmail } from '../utils/emailTypo';

/** 이메일 오타 안내: "혹시 ○○@naver.com 아닌가요? [바꾸기]" */
export default function EmailTypoHint({ email, onFix }) {
  const fixed = suggestEmail(email);
  if (!fixed) return null;
  return (
    <p className="error email-typo">
      <span>혹시 <b>{fixed}</b> 아닌가요?</span>
      <button type="button" className="btn btn-sm btn-soft" onClick={() => onFix(fixed)}>바꾸기</button>
    </p>
  );
}
