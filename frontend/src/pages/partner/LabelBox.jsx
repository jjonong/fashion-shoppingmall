import { useState } from 'react'
import Info from '../../components/Info.jsx'

export const MAX_LABELS = 5

/** 케어라벨·택 사진. 상품 사진과 따로 저장하고 고객에게 보이지 않음 (검수와 AI 채우기에만 씀) */
export default function LabelBox({ labels, uploading, disabled, onAdd, onRemove, ...mark }) {
  const [over, setOver] = useState(false)
  const full = labels.length + uploading >= MAX_LABELS
  const add = (files) => { const l = [...files].filter((f) => f.type.startsWith('image/')); if (l.length && !disabled && !full) onAdd(l) }
  return (
    <div className={'lb' + (over ? ' over' : '')} {...mark}
      onDragOver={(e) => { if ([...e.dataTransfer.types].includes('Files')) { e.preventDefault(); if (!full) setOver(true) } }}
      onDragLeave={(e) => { if (!e.currentTarget.contains(e.relatedTarget)) setOver(false) }}
      onDrop={(e) => { e.preventDefault(); e.stopPropagation(); setOver(false); add(e.dataTransfer.files) }}>
      <h4>라벨 사진 <small>{labels.length}/{MAX_LABELS}</small> <Info>의류 안쪽의 취급 표시 라벨이나 상품 태그 사진을 등록해 주십시오. 운영자가 소재, 혼용률, 제조국 및 세탁 기호를 검수할 때 사용합니다. 라벨 사진은 상품 사진과 별도로 저장되며 고객에게 공개되지 않습니다.</Info></h4>
      <div className="lb-l">
        {labels.map((url, i) => (
          <span key={url}>
            <a href={url} target="_blank" rel="noreferrer" title="크게 보기"><img src={url} alt={`라벨 사진 ${i + 1}`} /></a>
            <button type="button" disabled={disabled} onClick={() => onRemove(url)} aria-label={`라벨 사진 ${i + 1} 제거`} title="제거"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M7 7l10 10M17 7L7 17" /></svg></button>
          </span>
        ))}
        {!full && (
          <label className="lb-a"><input type="file" accept="image/*" multiple disabled={disabled} className="ph-file" onChange={(e) => { add(e.target.files); e.target.value = '' }} aria-label="라벨 사진 등록" />
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
          </label>
        )}
        {uploading > 0 ? <p role="status">업로드 중 {uploading}장</p> : labels.length === 0 && <p>소재·제조국 확인용 라벨 사진<br />고객에게 공개되지 않습니다.</p>}
      </div>
    </div>
  )
}
