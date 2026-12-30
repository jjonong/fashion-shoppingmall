import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at } from './AdminApp.jsx'
import Info from '../../components/Info.jsx'

/** 카테고리: 왼쪽에서 고르고 오른쪽에서 이름·순서·고시 유형·사용 여부를 고침 */
export default function AdminCategories() {
  const [data, setData] = useState(null)
  const [msg, setMsg] = useState(null)
  const [code, setCode] = useState(null)
  const [adding, setAdding] = useState(false)
  const load = useCallback(() => api('/admin/categories').then((d) => { setData(d); setCode((c) => c ?? d.categories[0]?.categoryCode) }).catch((e) => setMsg({ err: true, text: e.message })), [])
  useEffect(() => { load() }, [load])

  const save = async (path, body, next) => {
    setMsg(null)
    try {
      const r = await api('/admin/categories' + path, { method: 'POST', body })
      await load()
      setCode(next)
      setAdding(false)
      setMsg({ text: r.message })
    } catch (e) {
      setMsg({ err: true, text: e.message })
    }
  }
  const pick = (c, add = false) => { setMsg(null); setCode(c); setAdding(add) }
  const cat = data?.categories.find((c) => c.categoryCode === code)
  return (
    <>
      <h1 className="pt">카테고리</h1>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')} role="status">{msg.text}</div>}
      {data && (
        <div className="ad-cat">
          <section className="box">
            <h3>카테고리 {won(data.categories.length)}개</h3>
            <Tree all={data.categories} parent={null} code={code} pick={pick} />
          </section>
          {cat && (
            <section className="box">
              <h3>{adding ? `${cat.categoryName} 아래에 추가` : '카테고리 설정'}</h3>
              <Form key={cat.categoryCode + adding + cat.updatedAt} cat={cat} adding={adding} data={data} save={save} cancel={() => setAdding(false)} />
              {!adding && cat.depth < 4 && cat.active && <><button type="button" className="btn sm" disabled={cat.products > 0} onClick={() => pick(cat.categoryCode, true)}>+ 하위 카테고리 추가</button>{cat.products > 0 && <> <Info>상품이 바로 등록된 카테고리에는 하위를 만들 수 없습니다.</Info></>}</>}
            </section>
          )}
        </div>
      )}
    </>
  )
}

/** 하위까지 더한 상품 수 */
const total = (all, c) => c.products + all.filter((x) => x.parentCode === c.categoryCode).reduce((a, x) => a + total(all, x), 0)

function Tree({ all, parent, code, pick }) {
  const list = all.filter((c) => c.parentCode === parent)
  const holds = (c) => c.categoryCode === code || all.some((x) => x.parentCode === c.categoryCode && holds(x))
  return (
    <ul className="ad-tree">
      {list.map((c) => {
        const name = <button type="button" className={(c.categoryCode === code ? 'on' : '') + (c.active ? '' : ' off')} aria-pressed={c.categoryCode === code} onClick={() => pick(c.categoryCode)}>{c.categoryName}<small>{won(total(all, c))}{!c.active && ' · 숨김'}</small></button>
        return <li key={c.categoryCode}>{all.some((x) => x.parentCode === c.categoryCode) ? <details open={holds(c)}><summary aria-label={c.categoryName + ' 하위 펼치기'}>{name}</summary><Tree all={all} parent={c.categoryCode} code={code} pick={pick} /></details> : name}</li>
      })}
    </ul>
  )
}

function Form({ cat, adding, data, save, cancel }) {
  const [f, setF] = useState(adding ? { categoryCode: '', categoryName: '', sortOrder: '', noticeType: cat.noticeType, active: true }
    : { categoryName: cat.categoryName, sortOrder: String(cat.sortOrder), noticeType: cat.noticeType, active: cat.active })
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })
  const path = []
  for (let c = cat; c; c = data.categories.find((x) => x.categoryCode === c.parentCode)) path.unshift(c.categoryName)
  const submit = (e) => {
    e.preventDefault()
    const body = { ...f, sortOrder: f.sortOrder === '' ? null : Number(f.sortOrder) }
    if (adding) save('', { ...body, parentCode: cat.categoryCode }, f.categoryCode.trim().toUpperCase())
    else save('/' + cat.categoryCode, body, cat.categoryCode)
  }
  return (
    <form className="ad-reg" onSubmit={submit}>
      <table className="tb kv">
        <tbody>
          <tr><th>{adding ? '상위 카테고리' : '위치'}</th><td>{path.join(' > ')}</td></tr>
          <tr><th>카테고리 코드{adding && <> <Info>등록 후에는 변경할 수 없습니다.</Info></>}</th><td>{adding ? <><input className="in" value={f.categoryCode} maxLength={30} onChange={(e) => setF({ ...f, categoryCode: e.target.value.toUpperCase() })} placeholder="예: TOP_KNIT" aria-label="카테고리 코드" /></> : cat.categoryCode}</td></tr>
          <tr><th>이름</th><td><input className="in" value={f.categoryName} maxLength={50} onChange={set('categoryName')} aria-label="카테고리 이름" /></td></tr>
          <tr><th>정렬 순서</th><td><input className="in" value={f.sortOrder} inputMode="numeric" onChange={(e) => setF({ ...f, sortOrder: e.target.value.replace(/\D/g, '').slice(0, 3) })} placeholder={adding ? '미입력 시 맨 뒤' : ''} aria-label="정렬 순서" /></td></tr>
          <tr><th>품목 유형 <Info>대분류에 따라 결정됩니다.</Info></th><td>{data.itemTypes.find((x) => x.code === cat.itemType)?.name}</td></tr>
          <tr><th>고시 유형 기본값</th><td><select className="p-brand" value={f.noticeType} onChange={set('noticeType')} aria-label="고시 유형 기본값">{data.noticeTypes.map((n) => <option key={n.code} value={n.code}>{n.name}</option>)}</select></td></tr>
          {!adding && <tr><th>사용</th><td><div className="chips">{[[true, '사용'], [false, '숨김']].map(([v, l]) => <button key={l} type="button" className={'chip' + (f.active === v ? ' on' : '')} aria-pressed={f.active === v} onClick={() => setF({ ...f, active: v })}>{l}</button>)}</div></td></tr>}
          {!adding && <tr><th>직접 등록된 상품</th><td>{won(cat.products)}개{cat.products > 0 && <small>판매 중 {won(cat.onSale)}개 · <Link className="lnk" to={'/admin/goods?category=' + cat.categoryCode}>상품 보기</Link></small>}</td></tr>}
          {!adding && <tr><th>마지막 수정</th><td>{at(cat.updatedAt)}<small>{cat.updatedBy}</small></td></tr>}
        </tbody>
      </table>
      <div className="p-acts">
        <button type="submit" className="btn sm blk" disabled={!f.categoryName.trim() || (adding ? !f.categoryCode.trim() : f.sortOrder === '')}>{adding ? '추가' : '저장'}</button>
        {adding && <button type="button" className="btn sm" onClick={cancel}>닫기</button>}
      </div>
    </form>
  )
}
