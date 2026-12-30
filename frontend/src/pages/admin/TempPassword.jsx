/** 브랜드 관리자 임시 비밀번호: 발급한 화면에서 한 번만 */
export function TempPassword({ issued, onClose }) {
  return (
    <div className="msg ad-temp">
      {issued.message} <b>{issued.adminId}</b> 임시 비밀번호 <code>{issued.tempPassword}</code>
      <br />임시 비밀번호는 이 화면에서만 확인할 수 있습니다. 계정 소유자에게 직접 전달해 주십시오. 브랜드 관리자 센터(/partner)에 최초 로그인 시 새 비밀번호를 설정해야 합니다. {onClose && <button type="button" className="lnk" onClick={onClose}>닫기</button>}
    </div>
  )
}
