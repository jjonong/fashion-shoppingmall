// quiet = 화면이 스스로 다시 부름(useLive.jsx): 서버가 사용한 것으로 치지 않고, 로그인이 끝났어도 화면을 닫지 않음
// 서버 API 부르기: /api/... 로 JSON을 주고받음. 실패(400·404 등)면 서버가 보낸 문장을 담은 오류를 던짐
export async function api(path, { method = 'GET', body, quiet } = {}) {
  const res = await fetch('/api' + path, {
    method,
    headers: { ...(body !== undefined && { 'Content-Type': 'application/json' }), ...(quiet && { 'X-Auto-Refresh': '1' }) },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  const text = await res.text()
  const data = text ? JSON.parse(text) : null
  if (!res.ok) {
    const error = new Error(data?.message || '요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.')
    error.status = res.status
    error.data = data
    // 로그인이 끝남(정지·비밀번호 변경·시간 지남): 화면이 로그인 상태를 비우게 알림
    if (res.status === 401 && !quiet) window.dispatchEvent(new CustomEvent(path.startsWith('/partner') ? 'partner-401' : path.startsWith('/admin') ? 'admin-401' : 'member-401'))
    throw error
  }
  return data
}

/** 398000 → "398,000" */
export const won = (n) => (n ?? 0).toLocaleString('ko-KR')

/** 4.2 → "4.2" */
export const rating = (n) => Number(n ?? 0).toFixed(1)
