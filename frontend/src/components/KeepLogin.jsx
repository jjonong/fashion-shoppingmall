/** 로그인 화면의 아이디 저장 · 자동 로그인 (운영자 페이지·브랜드 관리자 센터). days = 자동 로그인 유지 일수, 0이면 자동 로그인 없음 */
export default function KeepLogin({ value, onChange, days }) {
  const box = (key, label) => <label><input type="checkbox" checked={value[key]} onChange={(e) => onChange({ ...value, [key]: e.target.checked })} />{label}</label>
  return (
    <>
      <div className="ad-keep">{box('saveId', '아이디 저장')}{days > 0 && box('autoLogin', '자동 로그인')}</div>
      {value.autoLogin && <p className="sub ad-keep-n">이 기기에서 {days}일 동안 비밀번호와 인증번호 입력 없이 로그인됩니다. 공용 PC에서는 자동 로그인을 사용하지 마십시오.</p>}
    </>
  )
}
