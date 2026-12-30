import { useState } from 'react'
import BrandMark from '../../components/BrandMark.jsx'
import { shrink } from '../../photo.js'

async function upload(file) {
  const photo = await shrink(file, 600, 600).catch(() => { throw new Error('이미지를 읽지 못했습니다. JPG, PNG, SVG 파일을 사용해 주십시오.') })
  const form = new FormData()
  form.append('file', photo, 'logo.jpg')
  const res = await fetch('/api/admin/brand-logos', { method: 'POST', headers: { 'X-Requested-With': 'fetch' }, body: form })
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new Error(data?.message || '로고를 업로드하지 못했습니다.')
  return data.url
}

/** 브랜드 로고 올리기. 파일은 바로 올라가고, 브랜드에는 [저장]·[입점 등록]을 누를 때 적용됨 */
export default function LogoField({ name, logo, onChange }) {
  const [busy, setBusy] = useState(false)
  const [over, setOver] = useState(false)
  const [error, setError] = useState(null)
  const add = async (files) => {
    const file = [...files].find((f) => f.type.startsWith('image/'))
    if (busy) return
    if (!file) { if (files.length) setError('이미지 파일을 선택해 주십시오.'); return }
    setBusy(true)
    setError(null)
    try { onChange(await upload(file)) } catch (e) { setError(e.message) } finally { setBusy(false) }
  }
  return (
    <>
      <div className={'lg' + (over ? ' over' : '')}
        onDragOver={(e) => { if ([...e.dataTransfer.types].includes('Files')) { e.preventDefault(); setOver(true) } }}
        onDragLeave={(e) => { if (!e.currentTarget.contains(e.relatedTarget)) setOver(false) }}
        onDrop={(e) => { e.preventDefault(); setOver(false); add(e.dataTransfer.files) }}>
        <label title={logo ? '로고 변경' : '로고 등록'}>
          <BrandMark name={name} logo={logo} size={72} />
          <i aria-hidden="true"><svg viewBox="0 0 16 16"><path d={logo ? 'M3 13l.6-2.8L10.7 3a1.4 1.4 0 012 0l.3.3a1.4 1.4 0 010 2L5.8 12.4z' : 'M8 3v10M3 8h10'} /></svg></i>
          <input type="file" accept="image/*" disabled={busy} onChange={(e) => { add(e.target.files); e.target.value = '' }} aria-label={logo ? '로고 변경' : '로고 등록'} />
        </label>
        <p role="status">{busy ? '업로드 중입니다.' : <>정사각형 이미지 권장<br />{logo ? <button type="button" className="btn sm" onClick={() => { onChange(''); setError(null) }}>로고 삭제</button> : '클릭하거나 파일을 끌어다 놓으십시오.'}</>}</p>
      </div>
      {error && <p className="ad-bad" role="alert">{error}</p>}
    </>
  )
}
