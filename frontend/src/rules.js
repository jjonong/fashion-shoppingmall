/** 비밀번호 규칙 (서버 MemberRules.passwordProblem과 같음, 서버가 한 번 더 검사). 맞으면 null */
export function passwordProblem(p, id) {
  if (p.length < 8 || p.length > 20) return '비밀번호는 8~20자로 입력해 주십시오.'
  if (/[^\x21-\x7e]/.test(p)) return '비밀번호에는 공백·한글을 쓸 수 없습니다.'
  const kinds = (/[A-Za-z]/.test(p) ? 1 : 0) + (/[0-9]/.test(p) ? 1 : 0) + (/[^A-Za-z0-9]/.test(p) ? 1 : 0)
  if (kinds < 2) return '비밀번호는 영문, 숫자, 특수문자 중 두 종류 이상을 조합해 주십시오.'
  if (id && p.toLowerCase().includes(id.toLowerCase())) return '비밀번호에 아이디를 넣을 수 없습니다.'
  return null
}
