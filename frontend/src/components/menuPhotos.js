// 헤더 펼침 메뉴 오른쪽 사진: 메뉴마다, 그 안의 분류(의류·신발·가방·잡화 / 브랜드 유형)마다 다른 사진
// 사진은 Unsplash(Unsplash License), [사진 번호, 작가] · 작가는 꼬리말 사진 작가 목록에
const CATS = ['CLOTHING', 'SHOES', 'BAG', 'ACC']
const cats = (...list) => Object.fromEntries(CATS.map((c, i) => [c, list[i]]))

const MENU_PHOTOS = {
  WOMEN: cats(['1624300862338-94028d2603a5', 'Andrew Neel'], ['1535043934128-cf0b28d52f95', 'Emily Pottiger'], ['1663229145211-94d321567f97', 'Jané Nel'], ['1611652022419-a9419f74343d', 'Kateryna Hliznitsova']),
  MEN: cats(['1642886513308-d21acc15057d', 'Mohamad Khosravi'], ['1777987601431-8d27d2039cc4', 'Husien Bisky'], ['1667687038826-3d00484bce96', 'Omar Tursić'], ['1586579724969-2cb96841bcb8', 'Christian Seymour']),
  NEW: cats(['1574201635302-388dd92a4c3f', 'Valna Studio'], ['1545194827-ee322a805bb8', 'Rangga Cahya Nugraha'], ['1605733513597-a8f8341084e6', 'mostafa mahmoudi'], ['1655255114527-d0a834d9a774', 'Jocelyn Morales']),
  BEST: cats(['1601379327928-bedfaf9da2d0', 'Tijana Drndarski'], ['1777987601677-3059be0e1388', 'Husien Bisky'], ['1758542988969-39a10168b2ce', 'kimia kazemi'], ['1518912217224-3b1ae276c89e', 'Debby Hudson']),
  EXCLUSIVE: cats(['1627130697816-4d71dbfe6a5b', 'Ron McClenny'], ['1562687848-c1664eff566d', 'Jonathan Borba'], ['1789110853982-ac028cd604ae', 'engin akyurt'], ['1721103428250-896d83207659', 'PRAHANT STUDIO']),
  // 브랜드 유형: 전체 / 디자이너 / 수입 / 자체
  BRAND: { '': ['1621261027519-a71ac66d5a68', 'Valeria Odnovol'], DESIGNER: ['1718963581980-2701a641a3ad', 'Branislav Rodman'], IMPORT: ['1621785847991-884bae1f95f1', 'Lasse Jensen'], OWN: ['1791064543809-5bde33c40e34', 'Caroline Badran'] },
}

/** 그 메뉴·분류의 사진 주소 (300x268 칸의 두 배 크기), 없으면 null */
export function menuPhoto(menu, key) {
  const p = MENU_PHOTOS[menu]?.[key]
  return p ? `https://images.unsplash.com/photo-${p[0]}?w=600&h=536&fit=crop&crop=faces,entropy&q=75&auto=format` : null
}

/** 펼침 메뉴 사진 작가 (메뉴는 모든 화면에 있어 꼬리말에 늘 표기) */
export const MENU_CREDITS = [...new Set(Object.values(MENU_PHOTOS).flatMap((m) => Object.values(m).map((p) => p[1])))]
