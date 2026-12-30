/** 반려된 상품에서 고칠 칸 찾기: 반려 사유의 말 + 규칙으로 찾은 확인할 점 */
export const FIELD_NAMES = {
  images: '이미지', labels: '라벨 사진', category: '카테고리', productName: '상품 이름', gender: '성별', price: '가격', detail: '상세 설명', colors: '컬러', sizes: '사이즈', stock: '재고',
  materials: '소재', cares: '세탁 기호', measures: '실측', notice: '고시', itemKind: '종류', manufacturer: '제조자', madeIn: '제조국', manufacturedYm: '제조연월',
}
const WORDS = {
  images: /사진|이미지|뒷모습/, category: /카테고리|분류/, productName: /상품 ?이름|상품명/, gender: /성별/, price: /가격|정가|판매가|할인/, colors: /컬러|색상/, sizes: /사이즈/, stock: /재고|옵션/,
  materials: /소재|혼용/, cares: /세탁|취급/, itemKind: /종류/, manufacturer: /제조자|제조사|수입자/, madeIn: /제조국|원산지/, manufacturedYm: /제조연월|제조일/,
}
// 이 말이 있으면 그 문장은 이 칸 이야기 ('소재와 핏을 상세 설명에 적어 주세요')
const ONLY = [['detail', /상세 ?설명|본문/], ['labels', /라벨 ?사진/], ['measures', /실측/]]

/** 반려 사유 문장마다 어느 칸 이야기인지 */
export function fieldsIn(reason) {
  const out = new Set()
  ;(reason || '').split(/[.!?\n]+/).filter((s) => s.trim()).forEach((s) => {
    const only = ONLY.find(([, re]) => re.test(s))
    const list = only ? [only[0]] : Object.keys(WORDS).filter((k) => WORDS[k].test(s))
    if (!list.length && /고시/.test(s)) list.push('notice')
    list.forEach((k) => out.add(k))
  })
  return [...out]
}

/** 그 칸에 지금 적힌 값 (처음 값과 견주어 고쳤는지 봄) */
const VALUE = {
  images: (f) => f.images.map((i) => i.url), labels: (f) => f.labels, category: (f) => f.categoryCode, productName: (f) => f.productName, gender: (f) => f.gender, price: (f) => [f.listPrice, f.salePrice],
  colors: (f) => [f.colors.map((c) => [c.name, c.colorCode]), f.notice.colorText], sizes: (f) => f.sizes.map((s) => s.label), stock: (f) => Object.values(f.options).map((o) => [o.stock, o.active]),
  materials: (f) => [f.materials.map((m) => [m.part, m.materialCode, m.ratio]), f.notice.materialText], cares: (f) => [f.cares, f.notice.careText], measures: (f) => f.measures,
  notice: (f) => f.notice, itemKind: (f) => f.notice.itemKind, manufacturer: (f) => [f.notice.manufacturerName, f.notice.importerName], madeIn: (f) => f.notice.madeIn, manufacturedYm: (f) => f.notice.manufacturedYm,
}
export const changed = (name, now, before) => (name === 'detail' ? now.html !== before.html : JSON.stringify(VALUE[name](now.f)) !== JSON.stringify(VALUE[name](before.f)))
