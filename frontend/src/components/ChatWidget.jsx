import { useEffect, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp } from '../AppContext.jsx'
import '../styles/chat.css'

const EXAMPLES = ['30만 원 이하 코트 추천해 줘', '출근할 때 들 가방 찾아 줘', '내 취향과 비슷한 고객들이 찾는 상품은?', '반품은 언제까지 돼요?']
const HIDE = /^\/(order|claim|login|join|find|password|dormant)(\/|$)/ // 결제·로그인처럼 한 가지에 집중하는 화면에서는 숨김

/** 쇼핑 도우미 (AI 챗봇): 오른쪽 아래 버튼 → 대화 창. 상품 이름·가격은 서버가 DB에서 읽어 준 카드로 보여 줌 */
export default function ChatWidget() {
  const { pathname } = useLocation()
  const { member } = useApp()
  const [chat, setChat] = useState(null) // { enabled, demo, maxLength, turns }
  const [open, setOpen] = useState(false)
  const [text, setText] = useState('')
  const [waiting, setWaiting] = useState(null) // 답을 기다리는 질문
  const [error, setError] = useState('')
  const panel = useRef(null)
  const log = useRef(null)
  const input = useRef(null)
  const fab = useRef(null)
  const productCode = pathname.match(/^\/products\/(\d+)$/)?.[1]
  const memberId = member?.memberId
  const known = member !== undefined

  // 로그인·로그아웃하면 대화를 다시 받음 (로그아웃하면 서버에서 지워짐)
  useEffect(() => {
    if (!known) return undefined
    let live = true
    api('/chat').then((r) => live && setChat(r)).catch(() => live && setChat(null))
    return () => { live = false }
  }, [known, memberId])

  // 새 말이 붙으면 맨 아래로
  useEffect(() => { if (open && log.current) log.current.scrollTop = log.current.scrollHeight }, [open, chat, waiting, error])
  useEffect(() => { if (open) input.current?.focus({ preventScroll: true }) }, [open])

  // 창 안에서 굴린 휠이 뒤 화면을 움직이지 않게
  useEffect(() => {
    const el = panel.current
    if (!open || !el) return undefined
    const stop = (e) => e.stopPropagation()
    el.addEventListener('wheel', stop)
    return () => el.removeEventListener('wheel', stop)
  }, [open])

  if (!chat?.enabled || HIDE.test(pathname)) return null

  const close = () => { setOpen(false); setTimeout(() => fab.current?.focus({ preventScroll: true })) }

  const ask = async (question) => {
    const q = question.trim()
    if (!q || waiting) return
    setWaiting(q)
    setText('')
    setError('')
    try {
      const turn = await api('/chat', { method: 'POST', body: { question: q, productCode } })
      setChat((c) => ({ ...c, turns: [...c.turns, turn] }))
    } catch (e) {
      setError(e.message)
      setText(q) // 다시 보낼 수 있게 되돌려 놓음
    } finally {
      setWaiting(null)
    }
  }

  const clear = async () => {
    try {
      await api('/chat/clear', { method: 'POST', body: {} })
      setChat((c) => ({ ...c, turns: [] }))
      setError('')
    } catch (e) {
      setError(e.message)
    }
  }

  if (!open) {
    return <button type="button" ref={fab} className="chat-fab" onClick={() => setOpen(true)} aria-label="AI 쇼핑 도우미 열기" title="AI 쇼핑 도우미">
      {/* 말풍선 + 반짝임 */}
      <svg width="28" height="28" viewBox="0 0 28 28" fill="none" aria-hidden="true">
        <path d="M14 4.25c5.8 0 10.25 3.9 10.25 8.9s-4.45 8.9-10.25 8.9c-1.2 0-2.35-.17-3.4-.48L5.9 23.9l.95-4.35c-1.95-1.6-3.1-3.85-3.1-6.4 0-5 4.45-8.9 10.25-8.9Z" stroke="currentColor" strokeWidth="1.5" strokeLinejoin="round" />
        <path className="chat-star" d="M14 8c.55 3.3 1.85 4.6 5.15 5.15C15.85 13.7 14.55 15 14 18.3c-.55-3.3-1.85-4.6-5.15-5.15C12.15 12.6 13.45 11.3 14 8Z" />
      </svg>
    </button>
  }
  return (
    <section ref={panel} className="chat" role="dialog" aria-label="쇼핑 도우미" onKeyDown={(e) => e.key === 'Escape' && close()}>
      <header className="chat-h">
        <b>쇼핑 도우미</b>{chat.demo && <span className="chat-demo">예시 답변</span>}
        {chat.turns.length > 0 && <button type="button" onClick={clear} disabled={!!waiting}>대화 삭제</button>}
        <button type="button" className="chat-x" onClick={close} aria-label="닫기">×</button>
      </header>
      <div className="chat-log" ref={log} aria-live="polite">
        <p className="chat-a">찾으시는 상품이나 궁금한 점을 남겨 주세요.<br />상품 추천부터 사이즈 선택, 쇼핑몰 이용까지 도와드릴게요.</p>
        {chat.turns.length === 0 && !waiting && (
          <div className="chat-ex">
            {(productCode ? ['이 상품 사이즈 어때요?', ...EXAMPLES.slice(1)] : EXAMPLES).map((x) => <button type="button" key={x} onClick={() => ask(x)}>{x}</button>)}
          </div>
        )}
        {chat.turns.map((t, i) => (
          <div key={i} className="chat-t">
            <p className="chat-q">{t.question}</p>
            <p className="chat-a">{t.answer}</p>
            {t.products.length > 0 && <div className="chat-ps">
              {t.products.map((p) => (
                <Link key={p.productCode} to={`/products/${p.productCode}`} onClick={() => window.matchMedia('(max-width:768px)').matches && setOpen(false)}>
                  <span className="chat-im" style={{ background: p.bgColor }}><img src={p.imageUrl} alt="" loading="lazy" /></span>
                  <span className="chat-pi"><small>{p.brandNameEn}</small><span>{p.productName}</span>
                    <b>{p.discountRate > 0 && <i>{p.discountRate}%</i>}{won(p.salePrice)}원</b></span>
                </Link>
              ))}
            </div>}
          </div>
        ))}
        {waiting && <div className="chat-t"><p className="chat-q">{waiting}</p><p className="chat-a chat-w">답을 찾고 있습니다…</p></div>}
        {error && <p className="chat-err" role="alert">{error}</p>}
      </div>
      <form className="chat-f" onSubmit={(e) => { e.preventDefault(); ask(text) }}>
        <input ref={input} value={text} onChange={(e) => setText(e.target.value)} maxLength={chat.maxLength} placeholder="무엇을 찾으세요?" aria-label="질문" />
        <button type="submit" disabled={!text.trim() || !!waiting}>보내기</button>
      </form>
      <p className="chat-n">AI의 답은 틀릴 수 있습니다. {chat.demo ? '' : '질문은 외부 AI 서비스(Anthropic)로 보내집니다. '}전화번호, 주소 등 개인정보는 입력하지 마세요.</p>
    </section>
  )
}
