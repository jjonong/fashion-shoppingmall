import { Link } from 'react-router-dom'
import { won } from '../api.js'

/** 유리 상자 하나 (비스듬히 본 육면체): 윗면 가운데 (x, y), 반 폭 a, 높이 h */
function Cube({ x, y, a, h, gold }) {
  const b = a * 0.52
  return (
    <g>
      <path d={`M${x - a},${y}L${x},${y + b}V${y + b + h}L${x - a},${y + h}z`} fill={gold ? 'url(#hl-g1)' : 'url(#hl-w1)'} />
      <path d={`M${x + a},${y}L${x},${y + b}V${y + b + h}L${x + a},${y + h}z`} fill={gold ? 'url(#hl-g2)' : 'url(#hl-w2)'} />
      <path d={`M${x},${y - b}L${x + a},${y}L${x},${y + b}L${x - a},${y}z`} fill={gold ? 'url(#hl-g0)' : 'url(#hl-w0)'} stroke="#fff" strokeOpacity=".9" strokeLinejoin="round" />
    </g>
  )
}

const Fill = ({ id, from, to, o = 1, p = 1 }) => <linearGradient id={id} x1="0" y1="0" x2="0" y2="1"><stop stopColor={from} stopOpacity={o} /><stop offset="1" stopColor={to} stopOpacity={p} /></linearGradient>

/**
 * 대시보드 맨 위 인사 상자 (운영자 페이지·브랜드 관리자 센터). 할 일이 있으면 많은 순으로 3개까지 바로가기.
 * @param name 로그인한 사람  @param jobs [{ label, count, to }] 지금 처리할 일
 */
export default function Hello({ name, jobs }) {
  const now = new Date()
  const left = jobs.filter((j) => j.count > 0).toSorted((a, b) => b.count - a.count)
  const total = left.reduce((a, j) => a + j.count, 0)
  return (
    <section className="box hl" aria-label="오늘 할 일">
      <div className="hl-t">
        <p>{now.getMonth() + 1}월 {now.getDate()}일 {'일월화수목금토'[now.getDay()]}요일</p>
        <h2>{name}님, 안녕하세요.<br />{total ? <>처리할 일이 <em>{won(total)}건</em> 있습니다.</> : '밀린 일이 없습니다.'}</h2>
        {left.length > 0 && <div className="hl-l">{left.slice(0, 3).map((j) => <Link key={j.label} to={j.to}>{j.label}<b>{won(j.count)}</b></Link>)}</div>}
      </div>
      <svg className="hl-art" viewBox="0 0 360 190" aria-hidden="true">
        <defs>
          <Fill id="hl-w0" from="#fff" to="#F3EDE1" /><Fill id="hl-w1" from="#EFE8DA" to="#FBF9F4" p={0.35} /><Fill id="hl-w2" from="#E2D8C5" to="#F5F0E6" p={0.4} />
          <Fill id="hl-g0" from="#EBD6AA" to="#D1AE6C" o={0.95} /><Fill id="hl-g1" from="#C39F5D" to="#EBDCBC" o={0.85} p={0.35} /><Fill id="hl-g2" from="#AE8A48" to="#DDC799" o={0.85} p={0.35} />
        </defs>
        <Cube x={92} y={92} a={62} h={52} />
        <Cube x={268} y={98} a={58} h={46} />
        <Cube x={180} y={118} a={46} h={30} gold />
        <g>
          <path d="M112,56L180,92V104L112,68z" fill="url(#hl-w1)" /><path d="M248,56L180,92V104L248,68z" fill="url(#hl-w2)" />
          <path d="M180,20L248,56L180,92L112,56z" fill="url(#hl-w0)" stroke="#fff" strokeLinejoin="round" />
          <path d="M158,62v-12M176,68v-26M194,64v-18" transform="translate(4 0)" stroke="url(#hl-g1)" strokeWidth="9" strokeLinecap="round" />
        </g>
        <Cube x={312} y={52} a={20} h={16} gold />
      </svg>
    </section>
  )
}
