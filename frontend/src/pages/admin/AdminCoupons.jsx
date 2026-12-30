import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, Pager } from './AdminApp.jsx'
import { State } from './AdminUi.jsx'
import Cols from '../../components/Cols.jsx'

export const COUPON_STATE = { ISSUING: '발급 중', SCHEDULED: '시작 전', PAUSED: '발급 중지', SOLD_OUT: '수량 소진', ENDED: '발급 종료' }
export const COUPON_TYPE = { CART: '장바구니', PRODUCT: '상품', SHIPPING: '배송비' }
export const ISSUE_TYPE = { DOWNLOAD: '내려받기', AUTO: '자동 발급', CODE: '쿠폰 번호', ADMIN: '운영자 지급' }
export const AUTO_TYPE = { JOIN: '가입', BIRTHDAY: '생일', GRADE: '매월 등급', REVIEW: '첫 리뷰' }
export const discount = (c) => (c.discountType === 'RATE' ? `${c.discountValue}%${c.maxDiscountAmount ? ` (최대 ${won(c.maxDiscountAmount)}원)` : ''}` : `${won(c.discountValue)}원`)

/** 쿠폰 목록 */
export default function AdminCoupons() {
  const [params, setParams] = useSearchParams()
  const state = params.get('state') || ''
  const issueType = params.get('issueType') || ''
  const q = params.get('q') || ''
  const page = Number(params.get('page')) || 1
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [search, setSearch] = useState(q)

  useEffect(() => {
    let alive = true
    api('/admin/coupons?' + new URLSearchParams(Object.entries({ state, issueType, q, page }).filter(([, v]) => v)))
      .then((d) => { if (alive) { setData(d); setError(null) } }).catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [state, issueType, q, page])

  const go = (n) => setParams(Object.fromEntries(Object.entries({ state, issueType, q, ...n }).filter(([, v]) => v)))
  return (
    <>
      <h1 className="pt">할인 쿠폰</h1>
      <div className="flt">
        <div className="chips">{[['', '전체'], ...Object.entries(COUPON_STATE)].map(([v, l]) => <button key={v} type="button" className={'chip' + (state === v ? ' on' : '')} onClick={() => go({ state: v })}>{l}</button>)}</div>
        <select className="p-brand" value={issueType} onChange={(e) => go({ issueType: e.target.value })} aria-label="발급 방식 선택">
          <option value="">발급 방식 전체</option>
          {Object.entries(ISSUE_TYPE).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
        </select>
        <form className="p-search ad-find" onSubmit={(e) => { e.preventDefault(); go({ q: search.trim() }) }}>
          <input className="in sm" value={search} maxLength={100} onChange={(e) => setSearch(e.target.value)} placeholder="쿠폰 이름·코드·번호·브랜드" aria-label="쿠폰 찾기" />
          <button type="submit" className="btn sm">찾기</button>
        </form>
        <Link className="btn sm blk ad-add" to="/admin/coupons/new">+ 쿠폰 등록</Link>
      </div>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <p className="p-count sub">{won(data.total)}종</p>
          <div className="tb-scroll">
            <table className="tb p-tb">
              <Cols w={[0, 130, 124, 88, 60, 166, 112, 84]} />
              <thead><tr><th>쿠폰</th><th>할인</th><th>발급 방식</th><th>발급</th><th>사용</th><th>발급 기간</th><th>상태</th><th></th></tr></thead>
              <tbody>
                {data.coupons.length === 0 && <tr><td colSpan="8" className="sub">쿠폰이 없습니다.</td></tr>}
                {data.coupons.map((c) => (
                  <tr key={c.couponCode}>
                    <td className="ad-l">{c.couponName}<br /><small>{c.couponCode} · {COUPON_TYPE[c.couponType]}{c.brandNameEn && ` · ${c.brandNameEn}`}</small></td>
                    <td>{discount(c)}</td>
                    <td>{ISSUE_TYPE[c.issueType]}{c.autoIssueType && <><br /><small>{AUTO_TYPE[c.autoIssueType]}{c.gradeCode && ` · ${c.gradeCode}`}</small></>}</td>
                    <td>{won(c.issuedCount)}{c.issueLimitCount && ` / ${won(c.issueLimitCount)}`}</td>
                    <td>{won(c.usedCount)}</td>
                    <td>{at(c.issueStartAt)}<br />~ {c.issueEndAt ? at(c.issueEndAt) : '계속'}</td>
                    <td><State code={c.state}>{COUPON_STATE[c.state]}</State></td>
                    <td><Link className="btn sm" to={`/admin/coupons/${c.couponCode}`}>보기</Link></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pager page={data.page} pages={data.pages} go={(n) => go({ page: n > 1 ? String(n) : '' })} />
        </>
      )}
    </>
  )
}
