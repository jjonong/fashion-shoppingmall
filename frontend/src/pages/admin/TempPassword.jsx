/** 브랜드 관리자 임시 비밀번호: 발급한 화면에서 한 번만 */
export function TempPassword({ issued, onClose }) {
  return (
    <div className="msg ad-temp">
      {issued.message} <b>{issued.adminId}</b> 임시 비밀번호 <code>{issued.tempPassword}</code>
      <br />임시 비밀번호는 지금만 확인할 수 있으니 본인에게 직접 전달해 주세요.<br />브랜드 관리자 센터(/partner)에 처음 로그인할 때 새 비밀번호를 정합니다. {onClose && <button type="button" className="lnk" onClick={onClose}>삭제</button>}
    </div>
  )
}
