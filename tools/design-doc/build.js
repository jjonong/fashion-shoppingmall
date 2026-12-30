// docs/erd.dbml → 패션 브랜드 입점형 쇼핑몰 DB 설계서 PDF (A4 세로)
// - 테이블 수·명세·관계·ERD·코드 사전은 DBML에서 자동 생성
// - 설계 판단 문장(CH)과 흐름도(diagrams.js)는 직접 쓴 것: 설계가 바뀌면 함께 고친다
// - ERD: Graphviz(@viz-js/viz), 흐름도/상태도: Mermaid, PDF: puppeteer-core + 로컬 Chrome
// 사용: npm run pdf                      (기본: ../../docs/erd.dbml → ../../docs/DB_설계서.pdf)
//       node build.js <in.dbml> <out.pdf> [미리보기 PNG 폴더]
const path = require('path');
const { ROOT, esc, noteOf, logicalOf, mm, fig, load, initViz, erSvg, head, mermaidInit, renderPdf, groupDesc, AREAS, areaOf } = require('./lib');
const { buildCodes } = require('./codes');
const { loadSeed } = require('./seed');
const D = require('./diagrams');

const src = process.argv[2] || path.join(ROOT, 'docs', 'erd.dbml');
const outPdf = process.argv[3] || path.join(ROOT, 'docs', 'DB_설계서.pdf');
const previewDir = process.argv[4];
const ctx = load(src);
const { S, tableMap, groups, groupOf, refs, fk, compositePk, fieldOf } = ctx;
const codes = buildCodes(S);
const seed = loadSeed(ctx);
const seedRows = Object.values(seed.seed || {}).reduce((n, rows) => n + rows.length, 0);
const today = new Date().toISOString().slice(0, 10);

const tLg = (t) => logicalOf(tableMap[t].note) || t;
const fLg = (t, c) => logicalOf(fieldOf(t, c).note) || c;
const gTitle = (g) => noteOf(g.note).replace(/^[^-]+- /, '');
const areaGroups = (p) => groups.filter((g) => areaOf(g.name).prefix === p);
const areaCount = (p) => areaGroups(p).reduce((n, g) => n + g.tables.length, 0);
const usedAreas = AREAS.filter((a) => areaCount(a.prefix) > 0);
const lg = (t) => `<b>${esc(tLg(t))}</b>`; // 문장 속 테이블 논리명
const callout = (title, body) => `<div class="callout"><b>${title}</b><p>${body}</p></div>`;
const dl = (rows) => `<table class="dec"><tbody>${rows.map(([a, b]) => `<tr><th>${a}</th><td>${b}</td></tr>`).join('')}</tbody></table>`;

// ---------- 전체 구조 ----------
function overview() {
  const cols = usedAreas.map((a) => `<div class="ov-col" style="--c:${a.color}">
    <div class="ov-head">${a.name}<span>${areaCount(a.prefix)}개</span></div>
    ${areaGroups(a.prefix).map((g) => `<div class="ov-card"><b>${esc(gTitle(g))}</b><div class="chips">${g.tables.map((t) => `<span>${esc(tLg(t.name))}</span>`).join('')}</div></div>`).join('')}
  </div>`).join('');
  const agg = {};
  refs.forEach((r) => {
    const a = areaOf(groupOf[r.child]).name, b = areaOf(groupOf[r.parent]).name;
    if (a === b) return;
    (agg[`${a}|${b}`] ||= new Set()).add(`${tLg(r.child)} → ${tLg(r.parent)}`);
  });
  const rows = Object.entries(agg).map(([k, set]) => {
    const [a, b] = k.split('|');
    return `<tr><td class="b">${a}</td><td class="arr">→</td><td class="b">${b}</td><td>${[...set].map(esc).join(' · ')}</td></tr>`;
  }).join('');
  return `<div class="ov">${cols}</div>
    <h3>영역 간 연결 <small>참조하는 테이블 → 참조되는 테이블</small></h3>
    <table class="ov-links"><thead><tr><th>참조하는 영역</th><th></th><th>참조되는 영역</th><th>관계</th></tr></thead><tbody>${rows}</tbody></table>`;
}

// ---------- 세부 영역 ERD ----------
function erSection(g) {
  const { svg, ext } = erSvg(ctx, g.tables.map((x) => x.name), { hideAudit: true });
  return `<section class="erd-page">
    <h3>ERD · ${esc(noteOf(g.note))} <small>${g.tables.length}개</small></h3>
    <p class="gdesc">${esc(groupDesc[g.name] || '')}</p>
    ${fig('ERD', svg, `키 컬럼(PK·FK·UK)만 표시, 전체 컬럼은 테이블 명세 참고${ext.length ? ` · 회색은 다른 세부 영역 테이블(PK만): ${ext.map(tLg).join(', ')}` : ''}`)}
  </section>`;
}

// ---------- 영역별 설계 판단 (직접 쓴 문장) ----------
const CH = {
  member: () => `
    ${fig('회원 상태', mm(D.memberStatus), '상태마다 시각 컬럼 짝: 정지 ↔ 정지 종료일시, 탈퇴 ↔ 탈퇴일시. 바뀔 때마다 회원 상태 이력 1행')}
    ${dl([
      ['회원 아이디가 PK', `가입 때 직접 정하는 아이디(영문 소문자 시작 4~20자)가 PK. 변경·재사용 불가라 탈퇴 후에도 ${lg('member_account')} 행을 남긴다. 다른 테이블의 회원 FK도 <code>varchar(20)</code>`],
      ['자체 가입 + 본인인증', '가입은 아이디·비밀번호 + 휴대폰 본인인증만. 이름·휴대폰·생년월일·성별·CI는 인증 결과로 채우고 만 14세 미만은 가입 불가. 소셜 계정은 가입 후 연동해서 소셜 로그인의 열쇠로 쓴다(같은 이메일이어도 자동으로 합치지 않음)'],
      ['이메일 인증은 가입할 때', '가입 화면에서 이메일로 받은 인증번호를 맞혀야 가입된다. 인증 안 된 이메일 상태가 없어 남의 주소를 먼저 차지하거나 오타 주소로 재설정 링크가 가는 일이 없고, 미인증 회원을 다루는 규칙도 필요 없다'],
      ['자주 바뀌는 값 분리', `로그인할 때마다 바뀌는 마지막 로그인일시·연속 실패 횟수·잠금 해제일시는 ${lg('member_login')}(1:1)로. 5회 실패 잠금은 상태가 아니라 잠금 해제일시라 시간이 지나면 저절로 풀린다`],
      ['체형과 리뷰', `${lg('member_body')}의 키·몸무게·평소 사이즈는 사이즈 추천과 "나와 비슷한 체형" 리뷰 필터에 쓰고, 리뷰를 쓸 때 그 시점 체형을 리뷰에 복사한다`],
      ['회원 등급', 'GREEN/BLUE/GOLD/BLACK(W컨셉 등급 벤치마킹). 최근 6개월 배송완료 금액 + 활동포인트로 매월 1일 재산정, 산정 결과와 점수는 등급 이력에. 혜택은 Y/N 컬럼 대신 행(자주 바뀜)'],
      ['약관 동의는 기록', `약관은 버전 행으로 쌓고, 동의·철회는 고치지 않는 행으로 쌓아 언제 어느 버전에 동의했는지 증명한다. 주문 때 동의(구매 조건·판매자 개인정보 제공)는 ${lg('order_terms_agreement')}에 주문과 함께 5년`],
    ])}
    ${fig('로그인', mm(D.login), '없는 아이디는 회원이 없어 기록하지 않는다. 자동 로그인 세션은 기기 1대 = 1행(리프레시 토큰 검색값, 사용할 때마다 교체)')}
    ${fig('탈퇴 처리', mm(D.withdraw), '개인정보는 바로 파기하고 법이 보관을 요구하는 기록만 기간 동안 남긴다')}`,

  brand: () => `
    ${dl([
      ['입점사 → 브랜드 → 상품', `플랫폼 → ${lg('seller')}(사업자) → 브랜드 여러 개 → 브랜드별 상품. 계약·세금계산서·정산은 사업자 단위라 입점사를 브랜드와 분리했다(한 회사가 여러 브랜드를 운영, 자체 브랜드는 플랫폼 운영사가 입점사). 주문 안에서는 ${lg('order_brand')}(주문 브랜드)로 브랜드별 묶음을 만들고 출고·취소 신청·반품·교환이 모두 이 단위에 붙는다`],
      ['판매자 정보', '상호·대표자·사업장 주소·고객센터 전화·이메일·사업자등록번호(UNIQUE)·통신판매업 신고번호는 통신판매중개자로서 상품 페이지에 보여 줄 입점사 정보. 브랜드에는 상품 정보 고시의 A/S 책임자·전화번호·품질보증기준 기본값을 두고 상품 등록 때 복사'],
      ['상태 연쇄', '입점사를 거래 정지·계약 해지하면 소속 브랜드를 같은 트랜잭션에서 일시 중지·퇴점으로 바꾸고 브랜드 상태 이력에 처리 주체 SYSTEM으로 남긴다. 입점사 상태는 운영자만 바꾸고 사유 필수(CHECK)'],
      ['찜 수는 브랜드 컬럼', `찜 수 캐시는 ${lg('brand')} 컬럼에 두고 ${lg('brand_like')}와 같은 트랜잭션에서 ±1. 찜 수만 바꾸는 갱신은 <code>updated_at = updated_at</code>을 함께 지정해 수정일시·수정자를 그대로 둔다(고객의 찜이 브랜드 정보 수정으로 기록되지 않게). 상품은 캐시가 7개이고 찜·리뷰마다 바뀌어 상품 집계로 분리했지만, 브랜드는 컬럼 하나이고 찜도 드물어 1:1 표를 두지 않았다`],
      ['브랜드 관리자', `입점사 직원 계정 ${lg('brand_user')}. 대표 관리자는 입점사의 모든 브랜드·정산, 담당자는 ${lg('brand_user_brand')}에 지정된 브랜드만. 담당 브랜드에 입점사 아이디를 관리자 FK·브랜드 FK 양쪽에 넣어 다른 입점사 브랜드 지정을 DB가 막는다. 고객 이름·연락처·주소를 보는 개인정보처리시스템 접속이라 ${lg('brand_user_access_log')}에 조회·다운로드·수정을 남기고 2년 보관(회원 로그인 기록과 따로)`],
      ['정산', `입점사 × 월 1장(${lg('settlement')}). 구매 확정된 상품만 정산해 반품 가능성이 끝난 돈만 지급한다. 정산 금액 = 상품 금액 − 브랜드 부담 할인 − 수수료 − 수수료 부가세 + 배송비 + 조정(CHECK). 수수료는 할인 전 상품 금액 기준, 플랫폼 쿠폰·포인트는 플랫폼 부담. 줄은 ${lg('settlement_item')}: 판매 +, 정산 후 환불 −(다음 달), 배송비, 반품·교환 배송비, 조정. 판매·배송비는 함수 기반 UNIQUE로 한 번만 정산`],
      ['수수료율은 주문에 고정', `${lg('seller_commission')}는 적용 시작일 이력이고, 주문할 때 그날의 수수료율을 주문 상세에 복사한다(배송비와 같은 원리: 규칙은 기준표, 결과는 주문). 10월 30일 주문이 11월에 구매 확정돼도 수수료율이 11월에 바뀌기 전 비율로 정산된다`],
      ['브랜드 아이디', '영문 소문자·숫자·하이픈. 브랜드관 URL에 쓰고 변경·재사용 불가. 화면 대표 표기는 영문명(UNIQUE)'],
      ['배송 정책은 브랜드당 1개', '기본 배송비 + 무료 배송 기준 금액 + 제주·도서산간 추가 배송비 + 반품(편도)·교환(왕복) 배송비 + 반품 주소. 제주·도서산간 판단은 플랫폼 공통 우편번호 표'],
      ['규칙은 브랜드, 결과는 주문', '주문 때 계산한 배송비(지역 추가분 포함)는 주문 브랜드에 고정한다. 정책이 바뀌어도 지난 주문은 그대로(상품 판매가 ↔ 주문 상세 판매가 스냅샷과 같은 원리)'],
    ])}`,

  product: () => `
    ${fig('상품 구조', mm(D.product), '옵션 = 컬러 × 사이즈. 재고는 옵션마다, 실측은 사이즈마다(컬러와 무관)')}
    ${dl([
      ['상품 코드', '숫자 채번 <code>varchar(20)</code>, 브랜드 접두사 없음, 상품 URL. 브랜드 품번은 선택 컬럼(브랜드 안 UNIQUE)'],
      ['카테고리 하나, 성별은 상품', '카테고리 트리는 하나(4단계까지)이고 여성/남성은 상품의 성별 WOMEN/MEN/UNISEX. 남녀공용 상품이 양쪽 메뉴에 나온다. 상품은 말단 카테고리 1개'],
      ['노출 조건', '<code>inspect_status = \'APPROVED\' AND status = \'ACTIVE\' AND sale_started_at &lt;= NOW()</code>. 판매 시작일시는 등록일시와 별개(검수 후 공개·예약 오픈). 품절은 상태가 아니라 옵션 재고 0'],
      ['상품 검수', '브랜드가 처음 등록한 상품은 운영자가 승인해야 보인다(검수 상태 검수 대기/승인/반려, 판매 상태와 별개). 반려·재요청이 오갈 수 있어 상품 검수 이력에 처리 유형·처리 주체·사유(반려 필수)를 남긴다. 승인 뒤 수정은 검수 없이 바로 반영하고 운영자가 사후 점검'],
      ['재입고 알림', '품절 옵션에 회원이 신청하고, 재고가 0에서 다시 생기면 배치가 한 번 알림을 보내 발송일시를 남긴다. 직접 신청한 정보성 알림이라 광고 수신 동의와 무관'],
      ['검색과 연관 검색어', `검색 1번 = ${lg('search_log')} 1행(회원·비회원, 브라우저 쿠키의 방문자 키로 연달아 검색 묶기, 행동 기록이라 90일 보관·탈퇴 시 삭제). 매일 새벽 배치가 같은 방문자가 30분 안에 이어 검색한 단어를 방문자 수로 세어 ${lg('search_related_keyword')}를 다시 계산한다. 연관 검색어를 눌러 이어진 검색은 세지 않아 보여 준 순위를 스스로 굳히지 않고, 운영자는 지정(맨 앞 고정)·숨김(행은 남겨 배치가 되살리지 않게)`],
      ['표준 데이터로 필터', '브랜드가 붙인 색 이름(크림 베이지)은 표준 색상에 연결해 필터에 쓴다. 소재는 부위별 혼용률, 세탁 방법은 ISO 3758 기호 41개 중 분류마다 1개(PK가 보장)'],
      ['상세 이미지는 본문', `갤러리(썸네일 포함)만 ${lg('product_image')} 행으로, 브랜드가 만든 긴 상세 이미지와 글은 ${lg('product_detail')} 본문 HTML 하나로`],
      ['정보 고시는 한 테이블', '고시 유형 5개(의류/구두·신발/가방/패션잡화/귀금속·시계)의 공통 항목은 NOT NULL 컬럼, 유형별 항목(종류·색상·중량·제조연월·주요 사양·보증서)은 NULL 가능 + 유형별 CHECK. 값은 브랜드 문구 그대로(공정거래위원회 고시 제2022-15호 별표와 대조)'],
      ['캐시와 재고는 1:1로 분리', `찜 수·리뷰 수·별점은 ${lg('product_stat')}, 재고 수량은 ${lg('product_option_stock')}. 주문·찜·리뷰마다 바뀌는 값을 떼어 상품·옵션 행에 쓰기 잠금이 걸리지 않게 한다(장바구니 담기·주문 상세 저장은 부모 행 읽기 잠금이 필요)`],
    ])}
    ${fig('재고 차감과 복원', mm(D.stock), '재고 수량 변경과 상품 재고 이력 1행은 같은 트랜잭션. 여러 옵션은 옵션 순서대로 차감(교착 방지), 장바구니는 차감하지 않는다')}`,

  order: () => `
    ${fig('주문 생성 (동시 주문 대응)', mm(D.orderCreate), 'MySQL 8.0에는 시퀀스가 없어 주문 번호는 채번 표에서 한 문장(INSERT … ON DUPLICATE KEY UPDATE last_no = LAST_INSERT_ID(last_no + 1))으로 받는다. 번호 건너뜀은 허용')}
    ${dl([
      ['주문 1건 = 결제 1번', '주문 번호는 주문일자 8자리 + 일련번호 6자리. 회원·비회원 모두 받고, 비회원은 주문 비밀번호(해시) + 휴대폰 인증으로 조회(CHECK: 회원 아이디 또는 비밀번호 중 하나 필수)'],
      ['영수증 줄기', `${lg('orders')} → ${lg('order_brand')}(브랜드별 상품 금액·배송비) → ${lg('order_item')}(옵션 스냅샷·수량·할인·포인트). 결제 금액 = 상품 금액 − 할인 금액 − 포인트 + 배송비(CHECK)`],
      ['스냅샷', '주문자·배송지·상품 이름·색상·사이즈·가격을 주문 당시 값으로 복사한다. 상품·회원 정보가 바뀌거나 탈퇴해도 주문은 5년 그대로'],
      ['장바구니는 저장만', '회원 장바구니는 옵션·수량만. 가격·할인·배송비·브랜드별 합계는 화면에서 현재가로 계산. 비회원은 브라우저에 두었다가 로그인 때 합친다'],
      ['상태 이력', '주문 상세 상태가 바뀔 때마다 이전 상태·상태·처리 주체 유형(고객/브랜드/운영자/시스템)·사유를 남긴다(되돌리기·운영자 처리는 사유 필수). 배송지 변경은 바뀌기 전 값을 이력에'],
      ['결제창 이탈', '가상계좌 발급 전인 결제 대기 주문은 30분 뒤 배치가 결제 실패·주문 취소·재고 복원'],
    ])}
    ${fig('주문 상세 상태', mm(D.orderItemStatus), '반품·교환·취소 신청 진행 중 상태는 주문 상세에 넣지 않고 각 신청의 상태로 본다')}
    ${fig('취소 신청 (결제 완료 후 출고 전)', mm(D.cancel), '처리 기한(1영업일)이 지나면 운영자 화면에 표시하고 자동 승인은 하지 않는다')}`,

  payment: () => `
    ${dl([
      ['결제 원장', `${lg('payment')} 1행 = 돈이 오간 거래 1건. 승인 PAY는 +, 취소 CANCEL은 − 금액. 주문별 완료 행의 합계 = 남은 결제 금액. 실패한 시도도 행으로 남긴다`],
      ['결제 수단 1개', '복합 결제는 받지 않는다. 포인트는 주문의 포인트 금액으로 처리. 예외로 고객 귀책 교환 배송비는 결제 유형 CLAIM_FEE로 같은 원장에 따로 결제'],
      ['완료 승인은 주문당 1개', '함수 기반 UNIQUE로 주문 결제의 완료 승인 행을 하나로 막고, PG 거래 번호는 (PG사, 거래 번호) UNIQUE라 PG 결과가 두 번 와도 한 번만 반영'],
      ['취소 정보는 원장 행에', '취소 행에 출처(주문 취소 신청 또는 반품)·취소 사유·환불 방법·환불 계좌를 함께 담아 취소 내역을 조인 없이 한 표에서 본다. 취소에만 쓰는 컬럼은 승인 행에서 비어 있고 CHECK로 보장'],
      ['비회원 환불 계좌', '회원은 회원 환불 계좌를 쓰고, 비회원은 취소·반품 신청에 암호화해 두었다가 환불하면 결제 취소 행으로 복사하고 신청 쪽은 비운다(끝난 신청에는 계좌가 남지 않게 CHECK)'],
      ['수단별 정보는 1:1', '카드(카드사·마스킹 번호·할부·승인번호)·가상계좌(은행·계좌·입금 기한)는 승인 행에 1:1로 붙여 원장이 수단별 컬럼으로 넓어지지 않게'],
      ['부분 취소', '회차마다 원장 취소 행 1개 + 결제 취소 상세(주문 상세 × 수량). 상세에 포인트 환원·배송비 환불·배송비 차감·쿠폰 차감을 줄별로 남겨 브랜드별 정산이 가능'],
      ['현금영수증', '현금성 결제(계좌이체·가상계좌·페이 머니) 공통. 부분 취소마다 취소 발급 행, 번호를 넣지 않으면 자진발급'],
    ])}
    <figure class="fig"><figcaption><b>결제 원장 예시</b> — 10만 원 주문, 첫 카드 승인 실패 → 재시도 성공 → 니트 1장(3만 원) 부분 취소</figcaption>
    <table class="mini"><thead><tr><th>결제 번호</th><th>거래 유형</th><th>원결제 번호</th><th>상태</th><th class="r">거래 금액</th><th>비고</th></tr></thead><tbody>
      <tr><td>1</td><td>PAY 승인</td><td></td><td>FAILED</td><td class="r">100,000</td><td>한도 초과, 합계에서 제외</td></tr>
      <tr><td>2</td><td>PAY 승인</td><td></td><td>COMPLETED</td><td class="r">100,000</td><td>누적 취소 금액 30,000 (캐시)</td></tr>
      <tr><td>3</td><td>CANCEL 취소</td><td>2</td><td>COMPLETED</td><td class="r">−30,000</td><td>취소 사유·환불 방법 + 결제 취소 상세 1줄</td></tr>
      <tr class="sum"><td colspan="4">완료 행 합계 = 남은 결제 금액</td><td class="r">70,000</td><td></td></tr>
    </tbody></table></figure>`,

  delivery: () => `
    ${fig('출고 상태', mm(D.shipment), '송장 1개 = 출고 1행. 멈출 때는 송장을 입력하지 않고 출고 준비로 둔다(배송 보류 상태 없음)')}
    ${dl([
      ['분할 출고 허용, 합포장 없음', '주문 브랜드 하나를 여러 출고로 나눌 수 있고, 다른 주문은 한 상자로 묶지 않는다(주문마다 배송비를 따로 받아 합치면 환불·정산을 다시 맞춰야 함)'],
      ['브랜드가 섞이지 않게', '출고 상세·신청 상세는 브랜드 아이디를 PK가 아닌 컬럼으로 두고 부모 FK와 주문 상세 FK 양쪽에 넣는다. 다른 브랜드 상품을 담으면 FK가 거부한다'],
      ['송장 번호는 UNIQUE 아님', '택배사가 송장 번호를 재사용해 5년 보관 중 겹칠 수 있어 (택배사, 송장 번호, 등록일시) 조회 인덱스. 웹훅은 가장 최근 출고에 연결'],
      ['반품·교환은 한 테이블', '회수·신청 상세·이력·상태 흐름이 같고 교환만 교환 옵션·재배송이 다르다. 교환은 같은 상품의 다른 옵션만, 교환 재배송은 출고를 재사용. 검수 후 승인 수량·재입고 수량을 따로'],
      ['구매 확정', '배송 완료 7일 후 자동. 진행 중인 반품·교환 신청이 있으면 건너뛴다'],
    ])}
    ${fig('반품·교환 신청 상태', mm(D.claim), '신청 유형 RETURN/EXCHANGE. 완료·거부·철회는 종료일시 한 컬럼')}`,

  benefit: () => `
    ${fig('쿠폰 발급 · 사용 · 취소', mm(D.coupon), '한 주문에 상품 쿠폰(줄마다 1장) + 장바구니 쿠폰 1장 + 배송비 쿠폰 1장')}
    ${dl([
      ['쿠폰·포인트는 주문 데이터', '할인은 주문 상세 줄마다 배분해야 부분 취소·정산이 되므로 결제 영역이 아니라 주문 + 혜택 영역. 사용은 결제 요청 때 재고 차감과 같은 트랜잭션'],
      ['비용 부담', '플랫폼/브랜드/나눠 부담 + 브랜드 부담 비율. 주문 때 브랜드 부담 금액을 계산해 고정하고 정산 근거로 쓴다'],
      ['적용 대상', '카테고리(하위 포함)·상품 중 정확히 하나를 nullable FK + CHECK로(다형 참조 대신). 제외 지정이 포함보다 우선, 행이 없으면 전체'],
      ['포인트', `${lg('member_point')} 잔액(조건부 UPDATE)과 ${lg('member_point_history')}. 적립 행마다 남은 포인트·만료일시(1년)를 두고 만료가 빠른 적립분부터 쓴다. 구매 적립은 주문 당시 등급 적립률로 계산해 고정, 구매 확정 때 지급`],
    ])}
    ${fig('포인트 사용 순서', mm(D.point), '')}`,

  community: () => `
    ${dl([
      ['구매자만, 한 번만', `${lg('product_review')}의 PK가 (주문 번호, 주문 상세 번호)라 주문 상세 1줄에 리뷰 1개를 DB가 보장한다. 회원 주문만, 작성 기한은 배송 완료 후 90일`],
      ['사이즈 정보', '사이즈 평가(작아요/정사이즈/커요), 신발은 발볼 평가. 작성 당시 체형과 공개 여부를 복사해 "나와 비슷한 체형" 필터에 쓴다'],
      ['집계는 같은 트랜잭션', '게시 상태 리뷰만 상품 집계(리뷰 수·별점 합계·평균·사이즈 평가 수)에 반영. 숨김·삭제하면 빼고, 도움돼요 수는 리뷰 행 캐시'],
      ['상품 문의', `${lg('product_question')}는 사지 않은 상품에도 물을 수 있어 주문이 아니라 (상품 코드, 문의 번호)가 PK. 비밀글은 작성자·그 브랜드·운영자만 내용을 보고, 답변은 ${lg('product_question_answer')} 1:1. 답변이 달린 뒤에는 고칠 수 없다(답변과 질문이 어긋나지 않게)`],
    ])}`,

  common: () => `
    ${dl([
      ['코드 사전', '상태·유형·수단 컬럼의 값 목록을 공통 코드 그룹 + 공통 코드 두 표에 모은다. 컬럼 설명 끝의 "공통 코드 {그룹}"이 연결 표시'],
      ['값 검사는 CHECK', '기존 컬럼은 varchar + CHECK 유지, FK 없음(FK를 걸려면 모든 테이블에 코드 그룹 컬럼이 필요). 코드를 추가하면 CHECK도 함께 고친다'],
      ['그룹 규칙', '물리명이 같은 컬럼은 한 그룹(테이블마다 CHECK로 좁힘), 테이블마다 값이 다르면 테이블 이름을 붙인 그룹. 기준표가 있는 코드(카테고리·택배사·회원 등급 등)와 Y/N은 제외'],
    ])}`,

  admin: () => `
    ${dl([
      ['계정 분리', `운영자는 회원·브랜드 관리자와 다른 ${lg('admin_user')} 표. 사람마다 따로 발급하고 공유하지 않으며, 퇴사하면 비밀번호·OTP 비밀키만 비우고 행은 남긴다`],
      ['역할과 권한', `한 사람에 역할 1개, 역할이 할 수 있는 일은 ${lg('admin_role_permission')}에 1개 = 1행. 코드에 고정하지 않아 배포 없이 바꾸고, 바꾼 내용은 권한 이력에 남는다`],
      ['로그인', 'OTP 앱 2차 인증. 5회 연속 실패하면 잠기고, 시간이 지나도 풀리지 않아 최고관리자가 푼다'],
      ['로그인 기기', `자동 로그인 기기 1대 = ${lg('admin_session')} 1행. 토큰은 해시만 두고 쓸 때마다 바꾸며 기한은 늘리지 않는다. 비밀번호 변경·정지·퇴사 때 모두 끊는다. 브랜드 관리자도 같은 구조(${lg('brand_user_session')})`],
      ['법정 기록', '권한 부여·변경·말소 3년, 접속 기록 2년(정보주체 5만 명 이상). 개인정보의 안전성 확보조치 기준 제5조·제6조·제8조(고시 제2026-9호, 2026-07-01 시행)'],
      ['업무 처리는 원래 표에', '상품 검수·회원 정지·입점사 상태·정산은 각 영역의 이력에 처리 주체 ADMIN과 A:운영자 아이디로 남긴다. 이 묶음은 누가 무엇을 할 수 있고, 누구의 정보를 봤는지만 맡는다'],
      ['방문 통계', `${lg('visit_daily')}은 한 방문자의 하루를 1행으로 두고 페이지뷰는 수만 올린다. 방문자 = 행 수, 페이지뷰 = 합계. 회원 아이디와 접속 IP는 받지 않고 90일 뒤 지운다. 가입자와 결제 완료 건수는 회원·주문 표에서 센다`],
      ['머문 시간', `${lg('visit_page_daily')}는 화면 유형마다, ${lg('visit_product_daily')}는 상품마다 하루 1행으로 조회 수와 머문 시간을 더한다. 방문자 키 없이 합계만 두어 누가 봤는지 알 수 없고, 평균은 저장하지 않고 계산한다. 오래 보지만 판매가 적은 상품을 주문과 견줘 찾는다`],
      ['매출 목표', `쇼핑몰 전체는 ${lg('admin_sales_goal')}(최고관리자), 브랜드별은 ${lg('brand_sales_goal')}(대표 관리자). 정하는 주체가 달라 표를 나눴다. 달성률은 주문·환불마다 바뀌는 값이라 저장하지 않고 화면을 열 때 계산한다`],
    ])}`,
};

// ---------- 테이블 명세 ----------
function fmtDefault(d) {
  if (!d) return '';
  return d.type === 'expression' ? d.value : d.type === 'string' ? `'${d.value}'` : String(d.value);
}
const SYS = new Set(['created_by', 'updated_by', 'created_at', 'updated_at']);
function tableHtml(t, no) {
  const cpk = compositePk(t);
  const rows = t.fields.map((f) => {
    const keys = [];
    if (f.pk || cpk.includes(f.name)) keys.push('<span class="k pk">PK</span>');
    if (fk[`${t.name}.${f.name}`]) keys.push('<span class="k fk">FK</span>');
    if (f.unique) keys.push('<span class="k uk">UK</span>');
    const ref = fk[`${t.name}.${f.name}`];
    let note = esc(noteOf(f.note));
    if (ref) note = `<span class="ref">→ ${esc(tLg(ref.split('.')[0]))} <i>${esc(ref)}</i></span>${note ? '<br>' + note : ''}`;
    return `<tr${SYS.has(f.name) ? ' class="sys"' : ''}><td class="lg">${esc(logicalOf(f.note))}</td><td class="c">${f.name}</td><td class="t">${esc(f.type.type_name)}</td>
      <td class="kc">${keys.join(' ')}</td><td class="nn">${f.not_null || f.pk || cpk.includes(f.name) ? 'Y' : ''}</td>
      <td class="d">${esc(fmtDefault(f.dbdefault))}</td><td>${note}</td></tr>`;
  }).join('');
  const idx = (t.indexes || []).filter((i) => !i.pk).map((i) =>
    `<li><code>${esc(i.name || '')}</code> ${i.unique ? '<b>UNIQUE</b> ' : ''}(${esc(i.columns.map((c) => c.value).join(', '))})${i.note ? ' — ' + esc(noteOf(i.note)) : ''}</li>`).join('');
  const pkLine = cpk.length > 1 ? `<li><b>복합 PK</b> (${cpk.join(', ')})</li>` : '';
  return `<section class="tbl"><h4><span class="no">${no}</span>${esc(logicalOf(t.note) || t.name)}<span class="phys">${t.name}</span></h4>
    <p class="tnote">${esc(noteOf(t.note))}</p>
    <table class="cols"><colgroup><col style="width:13%"><col style="width:15%"><col style="width:9%"><col style="width:6%"><col style="width:3.5%"><col style="width:9%"><col></colgroup>
    <thead><tr><th>논리명</th><th>물리명</th><th>타입</th><th>키</th><th>NN</th><th>기본값</th><th>설명</th></tr></thead><tbody>${rows}</tbody></table>
    ${pkLine || idx ? `<ul class="idx">${pkLine}${idx}</ul>` : ''}</section>`;
}

// ---------- 조립 ----------
const chapters = usedAreas.map((a, i) => ({ a, no: i + 5 }));
const specNo = chapters.length + 5;
let tno = 0;
const specHtml = groups.map((g, gi) => `
  <div class="spec-group">
    <h3>${specNo}.${gi + 1} ${esc(noteOf(g.note))} <small>${g.tables.length}개</small></h3>
    ${g.tables.map((x) => tableHtml(tableMap[x.name], ++tno)).join('')}
  </div>`).join('');
const relRows = refs.map((r) => `<tr><td>${esc(tLg(r.child))}.${esc(fLg(r.child, r.ccol))}<br><i>${r.child}(${r.ccols.join(', ')})</i></td><td class="c">${r.oneToOne ? '1 : 1' : 'N : 1'}</td><td>${esc(tLg(r.parent))}<br><i>${r.parent}(${r.pcols.join(', ')})</i></td></tr>`).join('');
const codeRows = codes ? codes.groups.map((g) => `<tr><td class="c">${g.code}</td><td class="b">${esc(g.name)}</td><td>${g.external ? `<span class="ext">${esc(g.external)}</span>` : g.codes.map((c) => `<span class="cd"><code>${c.code}</code> ${esc(c.name)}</span>`).join('')}</td></tr>`).join('') : '';

const makeHtml = () => `${head('패션 브랜드 입점형 쇼핑몰 DB 설계서')}

<section class="cover">
  <div class="band">
    <div class="eyebrow">DATABASE DESIGN DOCUMENT</div>
    <h1>패션 브랜드 입점형 쇼핑몰<br>DB 설계서</h1>
    <p class="lead">디자이너 브랜드 입점 편집숍 · 의류 · 신발 · 가방 · 잡화 · W컨셉 벤치마킹</p>
  </div>
  <div class="cover-stats">
    <div><b>${S.tables.length}</b><span>테이블</span></div>
    <div><b>${refs.length}</b><span>관계 (FK)</span></div>
    <div><b>${groups.length}</b><span>세부 영역</span></div>
    <div><b>${codes ? codes.groups.length : 0}</b><span>공통 코드 그룹</span></div>
  </div>
  <div class="areas">
    ${usedAreas.map((a) => `<div class="sc" style="--c:${a.color}"><b>${a.name}</b><span>${areaCount(a.prefix)}개</span><p>${esc(areaGroups(a.prefix).map(gTitle).join(' · '))}</p></div>`).join('')}
  </div>
  <table class="meta">
    <tr><th>DBMS</th><td>MySQL 8.0.16 이상 · InnoDB · utf8mb4 / utf8mb4_0900_ai_ci</td></tr>
    <tr><th>판매 방식</th><td>브랜드 입점형 (상품은 브랜드에 속하고, 주문은 브랜드별로 출고·취소·반품)</td></tr>
    <tr><th>원본</th><td>docs/erd.dbml → DDL docs/sql/schema.sql · 기초 데이터 docs/sql/seed.sql (${seedRows.toLocaleString()}행)</td></tr>
    <tr><th>ERD 웹페이지</th><td>https://jjonong.github.io/fashion-shoppingmall/erd/</td></tr>
    <tr><th>작성일</th><td>${today}</td></tr>
  </table>
</section>

<section class="toc page">
  <h2>목차</h2>
  <ol>
    <li>개요와 범위</li>
    <li>전체 구조</li>
    <li>공통 설계 원칙</li>
    <li>개인정보 보호와 법정 보관</li>
    ${chapters.map(({ a }) => `<li>${a.name} — ${esc(areaGroups(a.prefix).map(gTitle).join(' · '))}</li>`).join('')}
    <li>테이블 명세 (${S.tables.length}개)</li>
    <li>관계(FK) 전체 목록</li>
    <li>공통 코드 사전</li>
  </ol>

  <h2>1. 개요와 범위</h2>
  ${dl([
    ['서비스', '여러 디자이너 브랜드가 입점해 상품을 파는 패션 편집숍. W컨셉을 벤치마킹했다(PC 웹 1920 폭 레퍼런스)'],
    ['품목', '의류 · 신발 · 가방 · 잡화. 품목군마다 사이즈 체계 · 실측 항목 · 상품정보제공 고시 유형이 다르다. 뷰티는 범위 밖'],
    ['핵심 흐름', '회원 가입 → 장바구니 → 주문 · 결제 → 브랜드 출고 → 배송 완료 → 구매 확정 → 리뷰, 그 사이 취소 · 반품 · 교환과 쿠폰 · 포인트'],
    ['설계 방식', '묶음(세부 영역) 단위로 컬럼까지 확정하며 하나씩 추가. 원본은 dbml 한 파일이고 ERD 웹페이지 · DDL · 기초 데이터 SQL · 이 설계서는 모두 자동 생성'],
    ['검증', `DDL과 기초 데이터 ${seedRows.toLocaleString()}행을 로컬 MySQL 8.0에서 실제로 실행(CHECK · FK 위반 값이 거부되는지 포함). 금액 · 재고 이력 · 포인트 잔액 · 상품 집계가 서로 맞는지 대조 쿼리로 확인`],
    ['범위 밖 (나중)', '상품 Q&A · 신고, 가격 이력, 선물하기 흐름, 카드사 즉시 할인 · 무이자, 추천'],
  ])}
  ${fig('전체 흐름', mm(D.main), '')}
</section>

<section class="page">
  <h2>2. 전체 구조</h2>
  ${overview()}
</section>

<section class="page">
  <h2>3. 공통 설계 원칙</h2>
  ${dl([
    ['이름', '테이블 · 컬럼 · 인덱스 모두 소문자 snake_case. 인덱스 접두사 <code>uk_</code>(UNIQUE) · <code>ux_</code>(함수 기반 UNIQUE) · <code>ix_</code>(일반). MySQL 예약어 회피(member → member_account, order → orders)'],
    ['논리명', '모든 테이블 · 컬럼 설명 맨 앞에 [논리명]. 물리명이 같은 컬럼은 모든 테이블에서 논리명도 같게(member_id는 어디서나 회원 아이디), 이름 컬럼은 {대상}_name / {대상} 이름'],
    ['PK', '<b>AUTO_INCREMENT를 쓰지 않는다.</b> 바뀌지 않는 값이 있으면 그것이 PK(회원 아이디 · 브랜드 아이디 · 상품 코드 · 주문 번호). 자식은 부모 키 + 번호(부모별 MAX+1) 또는 코드의 복합 PK, 1:1 확장은 부모 PK 그대로'],
    ['타입', '금액 <code>bigint</code>, 카운트 <code>int</code>, 작은 수 <code>smallint</code>/<code>tinyint</code>, 비율 · 평점 <code>decimal</code>, 문자열 <code>varchar(n)</code>, 본문 <code>text</code>/<code>mediumtext</code>, 시각 <code>datetime</code>(TIMESTAMP 2038년 제한 · 시간대 변환 회피)'],
    ['코드 컬럼', '생애주기 <code>status</code>(시작은 ACTIVE, 상태마다 시각 컬럼 짝), 분류 <code>○○_type</code>, 기준표 참조 <code>○○_code</code>, 여부 <code>is_○○</code> Y/N. 값은 varchar + CHECK, 이름 · 정렬은 공통 코드'],
    ['시스템 컬럼', '모든 테이블 끝에 등록자 · 수정자 · 등록일시 · 수정일시 4개, 모두 NOT NULL. 등록자 · 수정자는 실제 주체 하나: 회원 아이디 / B:브랜드 관리자 / A:운영자 / GUEST(비회원 주문) / SYSTEM(배치 · PG · 택배사 웹훅). 수정일시는 ON UPDATE CURRENT_TIMESTAMP'],
    ['이력 테이블', '상태 · 재고 · 포인트처럼 바뀌는 값은 이력 행을 쌓는다. 처리 주체 유형 + 등록자 + 사유, 처리일시는 등록일시. 이력은 고치지 않는다'],
    ['캐시 컬럼', '찜 수 · 리뷰 수 · 별점 · 누적 취소 금액 등은 설명에 "캐시"로 표시하고 원본과 같은 트랜잭션에서 갱신. 자주 바뀌는 값은 1:1 테이블로 분리'],
    ['동시성', '재고 · 선착순 쿠폰 · 포인트는 조건부 UPDATE(남은 수량 ≥ 요청일 때만), 주문 번호는 채번 표, 중복 제출은 주문서 키 UNIQUE, PG 중복 결과는 거래 번호 UNIQUE'],
    ['인덱스', 'FK 컬럼마다 인덱스(복합 UNIQUE의 선두면 겸용). 목록 화면의 조건 · 정렬까지 포함한 복합 인덱스(예: 브랜드, 상태, 판매 시작일시)'],
    ['다형 참조', '대상 유형 + 아이디 대신 대상별 nullable FK + CHECK(정확히 하나)로 FK 무결성 유지'],
    ['MySQL 주의', '참조 동작(CASCADE · SET NULL)이 있는 FK 컬럼은 CHECK에 쓸 수 없어 그런 FK는 참조 동작 없이. 주문 · 결제 FK는 5년 보관이라 참조 동작 없음'],
  ])}
</section>

<section class="page">
  <h2>4. 개인정보 보호와 법정 보관</h2>
  <table class="mini"><thead><tr><th>정보</th><th>저장 방식</th><th>이유</th></tr></thead><tbody>
    <tr><td>비밀번호</td><td>bcrypt 해시 <code>password_hash</code></td><td>복원 불가, 재설정만. 최근 3개 재사용 금지(비밀번호 이력)</td></tr>
    <tr><td>휴대폰 번호</td><td>AES-256 <code>_enc</code> + HMAC-SHA256 검색값 <code>_hash</code></td><td>법적 의무는 아니지만 추가 보호. 번호는 경우의 수가 적어 단순 SHA-256은 대입으로 풀림</td></tr>
    <tr><td>계좌번호 · 현금영수증 발급 번호</td><td>AES-256 <code>_enc</code></td><td>법정 암호화 대상, 환불 · 발급 때 복호화</td></tr>
    <tr><td>CI · 토큰</td><td>HMAC / SHA-256 검색값만</td><td>비교만 하면 됨. 무작위 토큰은 SHA-256으로 충분</td></tr>
    <tr><td>이메일</td><td>평문</td><td>법적 암호화 대상 아님. UNIQUE · 대소문자 무시 · 아이디 찾기, 관리자 화면은 마스킹</td></tr>
  </tbody></table>
  <h3>법정 보관 기간</h3>
  <table class="mini"><thead><tr><th>기록</th><th>기간</th><th>근거</th><th>설계</th></tr></thead><tbody>
    <tr><td>계약 · 청약철회 · 대금결제 · 재화 공급</td><td>5년</td><td>전자상거래법</td><td>주문 · 결제 · 배송 테이블에 주문 당시 이름 · 연락처 · 주소 스냅샷, 회원 FK는 참조 동작 없음</td></tr>
    <tr><td>소비자 불만 · 분쟁 처리</td><td>3년</td><td>전자상거래법</td><td>취소 · 반품 · 교환 신청과 처리 이력</td></tr>
    <tr><td>표시 · 광고</td><td>6개월</td><td>전자상거래법</td><td>상품 정보 고시(변경 이력은 나중)</td></tr>
    <tr><td>로그인 기록</td><td>3개월</td><td>통신비밀보호법</td><td>로그인 기록, 등록일시 인덱스로 배치 삭제</td></tr>
    <tr><td>검색 기록</td><td>90일</td><td>자체 기준(개인정보 최소 보관)</td><td>검색 기록, 등록일시 인덱스로 배치 삭제. 연관 검색어는 집계 결과라 개인정보 아님</td></tr>
  </tbody></table>
  ${callout('탈퇴', '회원 행은 남기고 마스킹(아이디 재사용 방지), 개인정보 행은 삭제, 법정 기록은 기간 동안 유지 후 파기. 사유 통계용 탈퇴 정보는 남기되 자유 의견은 1년, CI 검색값은 30일 재가입 제한 뒤 NULL. 흐름은 5장 회원의 탈퇴 처리 도식')}
</section>

${chapters.map(({ a, no }) => `
<section class="page area" style="--c:${a.color}">
  <h2>${no}. ${a.name} <small>${areaCount(a.prefix)}개 · ${esc(areaGroups(a.prefix).map(gTitle).join(' · '))}</small></h2>
  ${CH[a.prefix] ? CH[a.prefix]() : ''}
</section>
${areaGroups(a.prefix).map(erSection).join('')}`).join('')}

<section class="page">
  <h2>${specNo}. 테이블 명세 <small>${S.tables.length}개</small></h2>
  <ul class="small">
    <li><span class="k pk">PK</span> 기본키 · <span class="k fk">FK</span> 외래키(→ 참조 대상) · <span class="k uk">UK</span> 단일 컬럼 UNIQUE · NN = NOT NULL. 복합 PK · 복합 UNIQUE · 함수 기반 인덱스 · 일반 인덱스는 표 아래</li>
    <li>회색 줄은 모든 테이블 끝의 시스템 컬럼(등록자 · 수정자 · 등록일시 · 수정일시)</li>
    <li>ERD 관계선: 까마귀발 = N, 세로줄 = 1, 원 = 0 허용. 복합 FK는 마지막 컬럼에서 선을 그린다</li>
  </ul>
  ${specHtml}
</section>

<section class="page">
  <h2>${specNo + 1}. 관계(FK) 전체 목록 <small>${refs.length}개</small></h2>
  <table class="rel"><thead><tr><th>자식 (FK)</th><th>관계</th><th>부모 (참조 대상)</th></tr></thead><tbody>${relRows}</tbody></table>
</section>

<section class="page">
  <h2>${specNo + 2}. 공통 코드 사전 <small>${codes ? codes.groups.length : 0}개 그룹</small></h2>
  <p class="small">코드 값은 컬럼에 저장되는 영문 코드. 각 컬럼은 CHECK로 이 중 허용 값만 받는다(테이블마다 좁힐 수 있음).</p>
  <table class="codes"><thead><tr><th>코드 그룹 코드</th><th>코드 그룹 이름</th><th>코드</th></tr></thead><tbody>${codeRows}</tbody></table>
</section>

${mermaidInit}
</body></html>`;

(async () => {
  if (codes && codes.errs.length) { console.error(codes.errs.join('\n')); process.exit(1); }
  await initViz();
  await renderPdf({ html: makeHtml(), name: 'design', outPdf, footer: '패션 브랜드 입점형 쇼핑몰 DB 설계서', previewDir });
})();
