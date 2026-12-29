import { useEffect, useState } from 'react'
import { api } from '../../api.js'
import { at } from './AdminApp.jsx'

/** 약관 보기 (조회만). 개정은 새 버전을 공지 기간과 함께 넣어야 해서 화면에서 바로 고치지 않음 */
export default function AdminTerms() {
  const [list, setList] = useState(null)
  const [error, setError] = useState(null)
  useEffect(() => { api('/admin/terms').then(setList).catch((e) => setError(e.message)) }, [])
  return (
    <>
      <h1 className="pt">약관</h1>
      <p className="sub">회원가입과 주문에서 동의를 받는 약관입니다. 지난 버전도 어느 문구에 동의했는지 확인할 수 있게 남겨 둡니다.</p>
      {error && <div className="msg err">{error}</div>}
      {list && (
        <section className="box ad-terms">
          {list.map((t) => (
            <details key={t.termsType + t.version}>
              <summary><b>{t.termsName}</b><span>{t.pointName} · {t.required ? '필수' : '선택'} · {t.version}판 · {at(t.effectiveAt).slice(0, 10)} 시행{t.now ? '' : new Date(t.effectiveAt) > new Date() ? ' 예정' : ' (지난 버전)'}</span></summary>
              <p>{text(t.content)}</p>
            </details>
          ))}
        </section>
      )}
    </>
  )
}

/** 약관 본문(HTML)에서 글만 */
const text = (html) => new DOMParser().parseFromString(html.replace(/<\/(p|h\d|li|div)>|<br\s*\/?>/gi, '$&\n'), 'text/html').body.textContent.trim()
