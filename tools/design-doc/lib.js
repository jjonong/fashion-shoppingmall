// 설계서 생성 공통 모듈: DBML 로드, Graphviz ERD, Mermaid/PDF 출력
// build.js(설계서 PDF)·erd-page.js·drawio.js·sql.js가 함께 쓴다.
const fs = require('fs');
const path = require('path');
const { Parser } = require('@dbml/core');
const puppeteer = require('puppeteer-core');

const ROOT = path.resolve(__dirname, '..', '..');
const esc = (s) => String(s ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
// note 앞의 [논리명]: 테이블·컬럼의 한글 이름. noteOf는 논리명을 뺀 설명, logicalOf는 논리명
const rawNote = (n) => (n && typeof n === 'object' ? n.value : n) || '';
const LOGICAL = /^\[([^\]]+)\]\s*/;
const noteOf = (n) => rawNote(n).replace(LOGICAL, '');
const logicalOf = (n) => (rawNote(n).match(LOGICAL) || [])[1] || '';
const mm = (code, cls = '') => `<pre class="mermaid ${cls}">${esc(code)}</pre>`;
const fig = (title, body, caption = '') =>
  `<figure class="fig"><figcaption><b>${title}</b>${caption ? ' — ' + caption : ''}</figcaption>${body}</figure>`;

function findChrome() {
  const p = process.env.CHROME_PATH || [
    'C:/Program Files/Google/Chrome/Application/chrome.exe',
    'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
    '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
    '/usr/bin/google-chrome',
  ].find((x) => fs.existsSync(x));
  if (!p) { console.error('Chrome/Edge를 찾지 못했습니다. CHROME_PATH 환경변수로 경로를 지정하세요.'); process.exit(1); }
  return p;
}

// ---------- DBML 로드 + 관계 정규화 ----------
function load(src) {
  const S = new Parser().parse(fs.readFileSync(src, 'utf8'), 'dbmlv2').schemas[0];
  const tableMap = Object.fromEntries(S.tables.map((t) => [t.name, t]));
  const groups = S.tableGroups;
  const groupOf = {};
  groups.forEach((g) => g.tables.forEach((t) => (groupOf[t.name] = g.name)));
  const refs = S.refs.map((r) => {
    const [a, b] = r.endpoints;
    let child = a, parent = b;
    if (a.relation === '1' && b.relation === '*') { child = b; parent = a; }
    return {
      // 복합 FK(예: (product_code, color_no))는 마지막 컬럼을 대표로 그림 (앞 컬럼은 보통 부모 FK와 겹침)
      child: child.tableName, ccol: child.fieldNames.at(-1), ccols: child.fieldNames,
      parent: parent.tableName, pcol: parent.fieldNames.at(-1), pcols: parent.fieldNames,
      oneToOne: a.relation === '1' && b.relation === '1',
    };
  });
  const fk = {};
  // 복합 FK는 모든 컬럼에 FK 표시 (선은 마지막 컬럼 대표). 대표 컬럼 매핑을 먼저, 앞 컬럼은 비어 있을 때만 채움
  refs.forEach((r) => (fk[`${r.child}.${r.ccol}`] = `${r.parent}.${r.pcol}`));
  refs.forEach((r) => r.ccols.forEach((c, i) => { const k = `${r.child}.${c}`; if (!fk[k]) fk[k] = `${r.parent}.${r.pcols[i]}`; }));
  const fieldOf = (t, c) => tableMap[t].fields.find((f) => f.name === c);
  const compositePk = (t) => ((t.indexes || []).find((i) => i.pk)?.columns || []).map((c) => c.value);
  const baseType = (f) => f.type.type_name.replace(/\(.*\)/, '').toUpperCase();
  const keyFields = (t) => {
    const cpk = compositePk(t);
    return t.fields.filter((f) => f.pk || cpk.includes(f.name) || f.unique || fk[`${t.name}.${f.name}`]);
  };
  const keyMark = (t, f) => {
    const k = [];
    if (f.pk || compositePk(t).includes(f.name)) k.push('PK');
    if (fk[`${t.name}.${f.name}`]) k.push('FK');
    if (f.unique) k.push('UK');
    return k.join(', ');
  };
  return { S, tableMap, groups, groupOf, refs, fk, fieldOf, compositePk, baseType, keyFields, keyMark };
}

// 관리자·처리자 감사 컬럼 → member_account 관계선은 상품/커뮤니티 ERD에서 생략 (명세 표에는 FK로 표시)
const AUDIT = new Set(['created_by', 'updated_by', 'changed_by', 'answered_by', 'handled_by', 'reviewer_id', 'requested_by']);
// 감사 컬럼 → 운영자 계정 선은 그리지 않는다 (거의 모든 테이블이 참조해 선이 엉킴. 상세 명세에는 FK로 표시).
// 등록자·수정자(created_by/updated_by)는 FK 없음(여러 주체를 담는 값). 운영자 테이블을 다시 만들어 선이 생겨도 어디서나 생략, 그 밖의 처리 관리자 컬럼이 생기면 운영 영역 ERD에서만 그린다
const isAdminAudit = (r, inner) => r.parent === 'admin_user' && AUDIT.has(r.ccol) && (r.ccol === 'created_by' || r.ccol === 'updated_by' || !(inner && inner.has('admin_user')));

// ---------- Graphviz ERD (컬럼 단위 연결, 까마귀발 표기) ----------
// tables: 그릴 테이블 이름 배열. 이 테이블들이 참조하는 다른 테이블은 회색(PK만)으로 함께 그린다.
// leftOf: { hub, tables } — hub 테이블을 참조하는 자식 중 tables에 든 것은 hub 왼쪽에 배치 (허브형 배치)
// 테이블 제목줄 색 (렌더 후 pill()이 이 색의 사각형과 행 상자 테두리(#ddd)를 같은 둥글기의 rect로 바꾼다)
const PILL = '#2B2B2B', PILL_EXT = '#BDBDBD';
const TITLE_SHIFT = 3; // 제목줄 글자를 행 글자 왼쪽 선에 맞추는 가로 보정(pt)
const RADIUS = 5; // 제목줄·행 상자 공통 모서리 둥글기 (사용자 요청: 살짝, 둘이 같게)
function pill(svg) {
  const box = (pts) => {
    const p = pts.trim().split(/\s+/).map((q) => q.split(',').map(Number));
    const xs = p.map((q) => q[0]), ys = p.map((q) => q[1]);
    const x = Math.min(...xs), y = Math.min(...ys);
    return `x="${x}" y="${y}" width="${Math.max(...xs) - x}" height="${Math.max(...ys) - y}" rx="${RADIUS}" ry="${RADIUS}"`;
  };
  return svg
    .replace(/<polygon fill="(#2b2b2b|#bdbdbd)" stroke="[^"]*" points="([^"]+)"\s*\/>/gi, (m, c, pts) => `<rect class="hd" fill="${c}" ${box(pts)}/>`)
    // 한글 제목이 Graphviz 계산상 위로 치우쳐 보여서, 제목줄 안 글자를 아래로 조금 내린다.
    // 가로는 행 글자와 왼쪽 선을 맞춘다 (행: 상자 테두리 1 + 칸 여백 6 = 7pt, 제목: 칸 여백 4pt → 3pt 오른쪽으로, 사용자 요청)
    .replace(/(<rect class="hd"[^>]*height="([\d.]+)"[^>]*\/>)([\s\S]*?)(?=<polygon|<rect|<\/g>)/g, (m, r, h, rest) =>
      r + rest.replace(/<text([^>]*) x="([\d.-]+)" y="([\d.-]+)"/g, (t, at, x, y) => `<text${at} x="${(+x + TITLE_SHIFT).toFixed(2)}" y="${(+y + h * 0.08).toFixed(2)}"`))
    // 행 상자 테두리: 줄무늬 행 위에 그려지도록 맨 뒤(</g> 앞)로 옮긴다
    .replace(/<g id="([^"]*node[^"]*)" class="node">([\s\S]*?)<\/g>/g, (m, id, body) => {
      let border = '';
      body = body.replace(/<polygon fill="none" stroke="#dddddd" points="([^"]+)"\s*\/>/i, (mm, pts) => ((border = `<rect class="box" fill="none" stroke="#dddddd" ${box(pts)}/>`), ''));
      return `<g id="${id}" class="node">${body}${border}</g>`;
    });
}
// ---------- 직각 관계선 (사용자 요청 2026-12-02: 선이 겹치지 않게, 직선과 직각으로만) ----------
// Graphviz(dot, 좌→우)가 정한 테이블 위치는 그대로 두고, 곡선 관계선을 가로·세로 선분으로 다시 그린다.
// - 테이블을 x 범위로 묶어 열을 만들고, 세로 선분은 열 사이 빈 칸(통로)에만 둔다
// - 세로 선분마다 자기 레인(x)을 갖고, 통로 안 레인 순서는 교차가 가장 적은 순서로 고른다(선끼리 겹치지 않음)
// - 한 컬럼에서 여러 선이 나가거나 들어오면 그 행을 높여(erDot) 선마다 다른 높이로 붙인다(시작·끝이 겹치지 않음)
// - 두 열 이상 건너가는 선은 Graphviz 곡선이 중간 열을 지나는 높이(테이블 사이 빈 곳)를 따라 계단식으로
// - 같은 열이거나 거꾸로 가는 선(자기 참조 등)은 열 바깥 통로로 돌아간다
// - 끝 모양(까마귀발·세로줄·동그라미)은 Graphviz 화살표 대신 가로 방향으로 직접 그린다
const PORT_GAP = 7; // 한 컬럼에 붙는 선 사이 간격(pt). erDot의 행 높이와 맞춘다
function ortho(svg) {
  const nums = (s) => (s.match(/-?[\d.]+(?:e-?\d+)?/g) || []).map(Number);
  const nodes = {};
  svg.replace(/<g id="[^"]*" class="node">\s*<title>([^<]+)<\/title>([\s\S]*?)<\/g>/g, (m, name, body) => {
    const xs = [], ys = [];
    body.replace(/points="([^"]+)"/g, (mm, p) => { const v = nums(p); for (let i = 0; i < v.length; i += 2) { xs.push(v[i]); ys.push(v[i + 1]); } });
    body.replace(/<rect[^>]*?x="([-\d.]+)" y="([-\d.]+)" width="([\d.]+)" height="([\d.]+)"/g, (mm, x, y, w, h) => { xs.push(+x, +x + +w); ys.push(+y, +y + +h); });
    if (xs.length) nodes[name] = { name, x1: Math.min(...xs), x2: Math.max(...xs), y1: Math.min(...ys), y2: Math.max(...ys) };
    return m;
  });
  const names = Object.keys(nodes);
  if (!names.length) return svg;
  // 열: x 범위가 겹치는 테이블끼리
  const cols = [];
  names.map((n) => nodes[n]).sort((a, b) => a.x1 - b.x1).forEach((b) => {
    const c = cols[cols.length - 1];
    if (c && b.x1 <= c.x2 + 1) c.x2 = Math.max(c.x2, b.x2); else cols.push({ x1: b.x1, x2: b.x2 });
  });
  names.forEach((n) => { const b = nodes[n]; b.col = cols.findIndex((c) => b.x1 >= c.x1 - 0.5 && b.x2 <= c.x2 + 0.5); });
  const M = 14; // 끝 모양이 들어갈 여유
  const gapOf = (i) => (i < 0 ? { g1: cols[0].x1 - 60, g2: cols[0].x1 - M } : i >= cols.length - 1 ? { g1: cols[cols.length - 1].x2 + M, g2: cols[cols.length - 1].x2 + 60 } : { g1: cols[i].x2 + M, g2: cols[i + 1].x1 - M });
  const edges = [];
  svg.replace(/<g id="([^"]*)" class="edge([^"]*)">\s*<title>([^<]+)<\/title>\s*<path[^>]*? d="([^"]+)"/g, (m, id, cls, title, d) => {
    const [ta, tb] = title.replace(/&#45;&gt;/g, '->').split('->').map((s) => s.split(':')[0].trim());
    const v = nums(d), pts = [];
    for (let i = 0; i < v.length; i += 2) pts.push([v[i], v[i + 1]]);
    if (!nodes[ta] || !nodes[tb] || pts.length < 2) return m;
    const near = (p, b) => Math.hypot(Math.max(b.x1 - p[0], 0, p[0] - b.x2), Math.max(b.y1 - p[1], 0, p[1] - b.y2));
    const a = pts[0], z = pts[pts.length - 1];
    const swap = near(a, nodes[tb]) + near(z, nodes[ta]) < near(a, nodes[ta]) + near(z, nodes[tb]);
    const mk = (cls.replace(/&#45;/g, '-').match(/mk-(\w+)-(\w+)/) || []).slice(1);
    const smp = [];
    for (let i = 0; i + 3 < pts.length; i += 3) for (let t = 0; t <= 1.0001; t += 0.05) {
      const u = 1 - t;
      smp.push([0, 1].map((k) => u * u * u * pts[i][k] + 3 * u * u * t * pts[i + 1][k] + 3 * u * t * t * pts[i + 2][k] + t * t * t * pts[i + 3][k]));
    }
    const yAt = (x) => smp.reduce((best, p) => (Math.abs(p[0] - x) < Math.abs(best[0] - x) ? p : best), smp[0] || a)[1];
    const s = swap ? nodes[tb] : nodes[ta], t = swap ? nodes[ta] : nodes[tb];
    // 끝점은 테이블 테두리에 붙인다(Graphviz 끝점은 칸 안쪽일 수 있음)
    // 자기 참조는 두 끝을 모두 오른쪽 테두리에 붙여 테이블 옆 ㄷ자로(테이블을 빙 돌아가지 않게)
    edges.push({ id, a: [s.x2, a[1]], z: [s === t ? t.x2 : t.x1, z[1]], s, t, same: s === t, yAt, mk: swap ? [mk[1], mk[0]] : mk });
    return m;
  });
  // 한 컬럼(같은 끝점)에 여러 선: 상대편 높이 순서로 PORT_GAP 간격으로 벌림
  const spread = (keyOf, other, idx) => {
    const g = {};
    edges.forEach((e) => (g[keyOf(e)] = g[keyOf(e)] || []).push(e));
    Object.values(g).forEach((list) => {
      if (list.length < 2) return;
      list.sort((p, q) => other(p) - other(q));
      list.forEach((e, k) => { e[idx][1] += (k - (list.length - 1) / 2) * PORT_GAP; e[idx + 'n'] = list.length; });
    });
  };
  // 참조만 하는 테이블 열(왼쪽 회색 부모 열·오른쪽 기준표 열): 상대편 높이 순서로 테이블을 다시 쌓아 선이 꼬이지 않게.
  // 바로 옆 열하고만 이어진 열만(중간 열을 지나는 선의 높이는 Graphviz 곡선 기준이라 건드리지 않음)
  const shift = {};
  cols.forEach((c, ci) => {
    const list = Object.values(nodes).filter((b) => b.col === ci);
    if (list.length < 2) return;
    const outE = (b) => edges.filter((e) => e.s === b && !e.same), inE = (b) => edges.filter((e) => e.t === b && !e.same);
    const src = list.every((b) => !inE(b).length && outE(b).every((e) => e.t.col === ci + 1));
    const snk = list.every((b) => !outE(b).length && inE(b).every((e) => e.s.col === ci - 1));
    if (!src && !snk) return;
    const key = (b) => { const es = src ? outE(b) : inE(b); return es.length ? es.reduce((a, e) => a + (src ? e.z[1] : e.a[1]), 0) / es.length : (b.y1 + b.y2) / 2; };
    const orig = [...list].sort((p, q) => p.y1 - q.y1);
    const gaps = orig.slice(1).map((b, i) => b.y1 - orig[i].y2);
    const gapAvg = gaps.length ? Math.max(10, gaps.reduce((a, g) => a + g, 0) / gaps.length) : 10;
    let cur = orig[0].y1;
    [...list].sort((p, q) => key(p) - key(q)).forEach((b) => {
      const dy = cur - b.y1;
      if (Math.abs(dy) > 0.1) { shift[b.name] = dy; b.y1 += dy; b.y2 += dy; }
      cur = b.y2 + gapAvg;
    });
  });
  edges.forEach((e) => { if (shift[e.s.name]) e.a[1] += shift[e.s.name]; if (shift[e.t.name]) e.z[1] += shift[e.t.name]; });
  // 자기 참조는 출발 행 다발에서 도착 쪽 끝에 둔다(다발 안쪽 선을 가로지르지 않게). 오른쪽에 붙는 도착점은 왼쪽 도착점과 따로 묶음
  spread((e) => `${e.s.name}|${e.a[1].toFixed(0)}`, (e) => (e.same ? (e.z[1] > e.a[1] ? 1e9 : -1e9) : e.z[1]), 'a');
  spread((e) => `${e.t.name}|${e.same ? 'E' : 'W'}|${e.z[1].toFixed(0)}`, (e) => e.a[1], 'z');
  // 세로 선분 계획: { gap, y1, y2, inL(들어오는 가로가 왼쪽에서), outL(나가는 가로가 왼쪽으로) }
  const vsegs = [];
  edges.forEach((e) => {
    const sc = e.s.col, tc = e.t.col;
    e.v = [];
    if (e.same) {
      e.v.push({ gap: sc, y1: e.a[1], y2: e.z[1], inL: true, outL: true });
    } else if (tc > sc) {
      let y = e.a[1];
      for (let g = sc; g < tc; g++) {
        const ny = g === tc - 1 ? e.z[1] : e.yAt((cols[g + 1].x1 + cols[g + 1].x2) / 2);
        e.v.push({ gap: g, y1: y, y2: ny, inL: true, outL: false });
        y = ny;
      }
    } else {
      const colNodes = (c) => Object.values(nodes).filter((b) => b.col === c);
      let yr;
      if (sc === tc) {
        const tn = e.t;
        if (e.s.y2 <= tn.y1) { const above = colNodes(tc).filter((b) => b.y2 <= tn.y1 + 0.5 && b !== tn); yr = ((above.length ? Math.max(...above.map((b) => b.y2)) : tn.y1 - 20) + tn.y1) / 2; }
        else { const below = colNodes(tc).filter((b) => b.y1 >= tn.y2 - 0.5 && b !== tn); yr = (tn.y2 + (below.length ? Math.min(...below.map((b) => b.y1)) : tn.y2 + 20)) / 2; }
      } else yr = Math.min(...Object.values(nodes).filter((b) => b.col >= tc && b.col <= sc).map((b) => b.y1)) - 10;
      e.v.push({ gap: sc, y1: e.a[1], y2: yr, inL: true, outL: true }, { gap: tc - 1, y1: yr, y2: e.z[1], inL: false, outL: false });
    }
    e.v.forEach((v) => vsegs.push(v));
  });
  // 통로마다 레인 순서: i가 j 왼쪽일 때 생기는 교차 수가 가장 적은 순서(인접 교환 반복)
  const inside = (y, v) => y > Math.min(v.y1, v.y2) + 0.5 && y < Math.max(v.y1, v.y2) - 0.5;
  const cost = (i, j) => // i 레인이 j 레인보다 왼쪽
    (j.inL && inside(j.y1, i) ? 1 : 0) + (j.outL && inside(j.y2, i) ? 1 : 0) + (!i.inL && inside(i.y1, j) ? 1 : 0) + (!i.outL && inside(i.y2, j) ? 1 : 0);
  const byGap = {};
  vsegs.forEach((v) => (byGap[v.gap] = byGap[v.gap] || []).push(v));
  Object.entries(byGap).forEach(([g, list]) => {
    list.sort((p, q) => (p.y1 + p.y2) - (q.y1 + q.y2));
    for (let pass = 0, moved = true; moved && pass < 200; pass++) {
      moved = false;
      for (let k = 0; k + 1 < list.length; k++) if (cost(list[k + 1], list[k]) < cost(list[k], list[k + 1])) { [list[k], list[k + 1]] = [list[k + 1], list[k]]; moved = true; }
    }
    const { g1, g2 } = gapOf(+g), n = list.length;
    list.forEach((v, k) => {
      v.x = +g < 0 ? g2 - 7 * (n - k) : +g >= cols.length - 1 ? g1 + 7 * (k + 1) : g1 + ((g2 - g1) * (k + 1)) / (n + 1);
    });
  });
  // 끝 모양: P에서 선 쪽으로 dir(+1 오른쪽, -1 왼쪽). 여러 선이 붙은 컬럼은 작게(옆 선과 안 겹치게)
  const C = '#555555';
  const marker = (type, P, dir, crowd) => {
    const h = crowd > 1 ? PORT_GAP / 2 - 1 : 4;
    const X = (o) => (P[0] + dir * o).toFixed(1);
    const tee = (o) => `<path fill="none" stroke="${C}" stroke-width="0.9" d="M${X(o)},${(P[1] - h).toFixed(1)} L${X(o)},${(P[1] + h).toFixed(1)}"/>`;
    const odot = (o) => `<ellipse fill="#ffffff" stroke="${C}" stroke-width="0.9" cx="${X(o)}" cy="${P[1].toFixed(1)}" rx="2.4" ry="2.4"/>`;
    const crow = () => `<path fill="none" stroke="${C}" stroke-width="0.9" d="M${X(0)},${(P[1] - h).toFixed(1)} L${X(7)},${P[1].toFixed(1)} L${X(0)},${(P[1] + h).toFixed(1)}"/>`;
    return { teetee: tee(3) + tee(6), teeodot: tee(3) + odot(8.4), crowodot: crow() + odot(10.4) }[type] || '';
  };
  const byId = Object.fromEntries(edges.map((e) => [e.id, e]));
  // 다시 쌓은 테이블은 도형·글자의 y 좌표를 옮긴다(transform은 웹페이지 드래그가 쓰므로 좌표 자체를)
  const moved = svg.replace(/(<g id="[^"]*" class="node">\s*<title>([^<]+)<\/title>)([\s\S]*?)(<\/g>)/g, (m, h, name, body, end) => {
    const dy = shift[name];
    if (!dy) return m;
    const b2 = body
      .replace(/points="([^"]+)"/g, (mm, p) => `points="${p.trim().split(/\s+/).map((q) => { const [x, y] = q.split(','); return `${x},${(+y + dy).toFixed(2)}`; }).join(' ')}"`)
      .replace(/ y="(-?[\d.]+)"/g, (mm, y) => ` y="${(+y + dy).toFixed(2)}"`);
    return h + b2 + end;
  });
  const out = moved.replace(/(<g id="([^"]*)" class="edge[^"]*">\s*<title>[^<]+<\/title>\s*)<path([^>]*?) d="[^"]+"\s*\/>([\s\S]*?)<\/g>/g, (m, head, id, attrs) => {
    const e = byId[id];
    if (!e) return m;
    const P = [e.a];
    let y = e.a[1];
    e.v.forEach((v) => { P.push([v.x, y]); P.push([v.x, v.y2]); y = v.y2; });
    P.push([e.z[0], y]);
    e.P = P;
    const dd = 'M' + P.map((p) => `${p[0].toFixed(1)},${p[1].toFixed(1)}`).join(' L');
    return `${head}<path${attrs} d="${dd}"/>${marker(e.mk[0], e.a, 1, e.an || 1)}${marker(e.mk[1], e.z, e.same ? 1 : -1, e.zn || 1)}</g>`;
  });
  if (module.exports.__onOrtho) module.exports.__onOrtho({ edges, nodes }); // 검사용(orthoCheck)
  return out;
}
// 직각 선 검사: 다른 선과 같은 직선 위에서 겹치는 구간, 교차, 테이블을 지나는 선분 수
function orthoCheck({ edges, nodes }) {
  const segs = [];
  edges.forEach((e, ei) => { for (let i = 0; i + 1 < e.P.length; i++) { const [p, q] = [e.P[i], e.P[i + 1]]; if (Math.hypot(p[0] - q[0], p[1] - q[1]) > 0.3) segs.push({ ei, h: Math.abs(p[1] - q[1]) < 0.3, p, q }); } });
  let overlap = 0, cross = 0, through = 0;
  const lo = (s, k) => Math.min(s.p[k], s.q[k]), hi = (s, k) => Math.max(s.p[k], s.q[k]);
  for (let i = 0; i < segs.length; i++) for (let j = i + 1; j < segs.length; j++) {
    const A = segs[i], B = segs[j];
    if (A.ei === B.ei) continue;
    if (A.h === B.h) {
      const k = A.h ? 1 : 0, r = A.h ? 0 : 1;
      if (Math.abs(A.p[k] - B.p[k]) < 1 && Math.min(hi(A, r), hi(B, r)) - Math.max(lo(A, r), lo(B, r)) > 0.5) overlap++;
    } else {
      const H = A.h ? A : B, V = A.h ? B : A;
      if (V.p[0] > lo(H, 0) + 0.5 && V.p[0] < hi(H, 0) - 0.5 && H.p[1] > lo(V, 1) + 0.5 && H.p[1] < hi(V, 1) - 0.5) cross++;
    }
  }
  segs.forEach((s) => Object.values(nodes).forEach((b) => {
    const x1 = lo(s, 0), x2 = hi(s, 0), y1 = lo(s, 1), y2 = hi(s, 1);
    if (x2 > b.x1 + 1 && x1 < b.x2 - 1 && y2 > b.y1 + 1 && y1 < b.y2 - 1) through++;
  }));
  return { overlap, cross, through };
}

function erDot(ctx, tables, { hideAudit = false, leftOf = null } = {}) {
  const { tableMap, refs, fieldOf, compositePk, baseType, keyFields, keyMark } = ctx;
  const inner = new Set(tables);
  const rels = refs.filter((r) => inner.has(r.child) && !(hideAudit && r.parent === 'member_account' && AUDIT.has(r.ccol)) && !isAdminAudit(r, inner));
  const ext = [...new Set(rels.filter((r) => !inner.has(r.parent)).map((r) => r.parent))];
  const F = 'Malgun Gothic';
  let dot = `digraph G {
  graph [rankdir=LR, nodesep=0.28, ranksep=1.0, splines=spline, bgcolor="transparent", fontname="${F}", pad=0.1];
  node [shape=plain, fontname="${F}", fontsize=10];
  edge [color="#555555", penwidth=0.9, arrowsize=0.7, dir=both];\n`;
  // 제목줄 논리명 뒤 보정 (wide보다 작게: 물리명과 겹치지 않을 만큼만, 남는 폭은 물리명 뒤에)
  const gap = (s) => '&nbsp;'.repeat(Math.round(((s || '').match(/[^\x00-\x7f]/g) || []).length * 0.75));
  const xesc = (s) => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  // Graphviz(viz.js)는 한글 폭을 실제보다 좁게 계산해 옆 칸과 겹치므로, 한글 글자 수만큼 공백을 덧붙여 칸 폭을 맞춘다
  const wide = (s) => '&nbsp;'.repeat(Math.ceil(((s || '').match(/[^\x00-\x7f]/g) || []).length * 1.4));
  // 구조 설계 단계라 논리명(한글)을 앞에 크게, 물리명은 뒤에 작은 회색 고정폭으로
  // 테이블 모양 (사용자 참고 이미지 docs/화면 캡처_erd.png): 검정 알약 모양 제목줄(논리명 굵게 + 물리명 작게),
  // 회색/흰색 줄무늬 행을 연회색(#ddd) 테두리 상자로 감싸고, 상자는 제목줄과 같은 가로 길이 (사용자 요청). 알약 모양은 렌더 후 pill()이 rect rx로 바꾼다
  const zebra = (i) => (i % 2 === 0 ? '#FFFFFF' : '#F5F5F5'); // 첫 행은 흰색 (사용자 요청)
  const row = (port, name, type, key, opts = {}) =>
    `<TR><TD PORT="${port}_i" ALIGN="LEFT" BGCOLOR="${opts.bg}"${opts.h ? ` HEIGHT="${opts.h}"` : ''}><FONT POINT-SIZE="9.5" COLOR="#111111">${opts.b ? '<B>' + xesc(opts.lg || name) + '</B>' : xesc(opts.lg || name)}${wide(opts.lg)}</FONT></TD>` +
    `<TD ALIGN="LEFT" BGCOLOR="${opts.bg}"><FONT FACE="Consolas" POINT-SIZE="8" COLOR="#9a9a9a">${name}</FONT></TD>` +
    `<TD ALIGN="LEFT" BGCOLOR="${opts.bg}"><FONT FACE="Consolas" POINT-SIZE="7.5" COLOR="#777777">${type}</FONT></TD>` +
    `<TD PORT="${port}_o" ALIGN="RIGHT" BGCOLOR="${opts.bg}"><FONT POINT-SIZE="8" COLOR="${key.includes('PK') ? '#000000' : '#777777'}"><B>${key}</B></FONT></TD></TR>`;
  const title = (t, name, bg, sub) =>
    `<TR><TD ALIGN="LEFT" BGCOLOR="${bg}" CELLPADDING="4"><FONT COLOR="white" POINT-SIZE="11"><B>${xesc(logicalOf(t.note) || name)}${gap(logicalOf(t.note))}</B></FONT><FONT COLOR="${sub}" POINT-SIZE="8.5">&nbsp;&nbsp;${name}${wide(logicalOf(t.note))}&nbsp;&nbsp;&nbsp;</FONT></TD></TR>`;
  // 제목행과 행 상자 사이 간격은 CELLSPACING으로 (빈 행은 Graphviz 최소 높이 때문에 너무 넓어짐, 사용자 요청으로 좁힘)
  const table = (head, rows) =>
    `<TABLE BORDER="0" CELLBORDER="0" CELLSPACING="2" CELLPADDING="0">${head}` +
    `<TR><TD><TABLE BORDER="1" COLOR="#DDDDDD" CELLBORDER="0" CELLSPACING="0" CELLPADDING="6">${rows}</TABLE></TD></TR></TABLE>`;
  // 그림에 보이는 컬럼(포트): 본 테이블은 키 컬럼, 회색 참조 테이블은 PK만
  const ports = {};
  for (const name of inner) ports[name] = keyFields(tableMap[name]).map((f) => f.name);
  for (const name of ext) { const t = tableMap[name]; ports[name] = t.fields.filter((f) => f.pk || compositePk(t).includes(f.name)).map((f) => f.name); }
  // 복합 FK는 그 테이블의 다른 FK가 쓰지 않는 컬럼으로 선을 잇는다(여러 선이 한 행에 몰려 겹치지 않게). 없으면 마지막 컬럼
  const used = {};
  rels.forEach((r) => r.ccols.forEach((c) => (used[r.child + '.' + c] = (used[r.child + '.' + c] || 0) + 1)));
  const lines = rels.map((r) => {
    let k = r.ccols.length - 1, best = Infinity;
    for (let i = r.ccols.length - 1; i >= 0; i--) {
      const ok = ports[r.child].includes(r.ccols[i]) && (ports[r.parent] || []).includes(r.pcols[i]);
      const u = (used[r.child + '.' + r.ccols[i]] || 0) + (ok ? 0 : 100);
      if (u < best) { best = u; k = i; }
    }
    let ccol = r.ccols[k], pcol = r.pcols[k];
    if (!ports[r.child].includes(ccol)) ccol = ports[r.child][0];
    if (!(ports[r.parent] || []).includes(pcol)) pcol = (ports[r.parent] || [pcol])[0];
    // 뒤집기(부모를 자식 오른쪽에): 허브형 배치, 또는 회색 참조 테이블이 이 그림 안의 다른 부모를 가진 자식만 가리킬 때(기준표가 자식 오른쪽에 붙어 부모→자식 선 다발을 가로지르지 않게)
    // 회색 참조 테이블은 그 테이블의 모든 선이 조건을 만족할 때만 오른쪽으로(한 테이블이 양쪽에 걸쳐 빙 돌아가는 선이 생기지 않게)
    const hasInnerParent = (c) => rels.some((q) => q.child === c && q.parent !== c && inner.has(q.parent));
    const flip = !!(leftOf && r.parent === leftOf.hub && leftOf.tables.includes(r.child)) || (!inner.has(r.parent) && rels.filter((q) => q.parent === r.parent).every((q) => hasInnerParent(q.child)));
    return { r, ccol, pcol, flip };
  });
  // 한 컬럼에 선이 여러 개 붙으면 그 행을 높여 선마다 다른 높이로 붙인다(ortho의 PORT_GAP 간격)
  const fan = {};
  const bump = (k) => (fan[k] = (fan[k] || 0) + 1);
  lines.forEach(({ r, ccol, pcol, flip }) => { bump(`${r.parent}.${pcol}.${flip ? 'i' : 'o'}`); bump(`${r.child}.${ccol}.${flip ? 'o' : 'i'}`); });
  const hOf = (t, c) => { const n = Math.max(fan[`${t}.${c}.i`] || 0, fan[`${t}.${c}.o`] || 0); return n > 1 ? Math.ceil(n * PORT_GAP + 8) : 0; };
  const nodeDot = {};
  for (const name of inner) {
    const t = tableMap[name];
    const kf = keyFields(t);
    const others = t.fields.length - kf.length;
    let rows = kf.map((f, i) => row(f.name, f.name, baseType(f), keyMark(t, f).replace(/, /g, ' '), { b: keyMark(t, f).includes('PK'), bg: zebra(i), lg: logicalOf(f.note), h: hOf(name, f.name) })).join('');
    if (others > 0) rows += `<TR><TD COLSPAN="4" ALIGN="LEFT" BGCOLOR="${zebra(kf.length)}"><FONT POINT-SIZE="8" COLOR="#9a9a9a">+ ${others}개 컬럼 더 있음</FONT></TD></TR>`;
    nodeDot[name] = `  ${name} [label=<${table(title(t, name, PILL, '#bdbdbd'), rows)}>];\n`;
  }
  dot += Object.values(nodeDot).join('');
  for (const name of ext) {
    const t = tableMap[name];
    const pk = t.fields.filter((f) => f.pk || compositePk(t).includes(f.name));
    dot += `  ${name} [label=<${table(title(t, name, PILL_EXT, '#f2f2f2'), pk.map((f, i) => row(f.name, f.name, baseType(f), 'PK', { bg: zebra(i), lg: logicalOf(f.note), h: hOf(name, f.name) })).join(''))}>];\n`;
  }
  for (const { r, ccol, pcol, flip } of lines) {
    const f = fieldOf(r.child, ccol);
    const nullable = !f.not_null && !f.pk && !compositePk(tableMap[r.child]).includes(ccol);
    const tail = nullable ? 'teeodot' : 'teetee';
    const head = r.oneToOne ? 'teeodot' : 'crowodot';
    // 끝 모양은 ortho()가 직접 그린다 (class: mk-시작쪽-끝쪽)
    if (flip) dot += `  ${r.child}:${ccol}_o:e -> ${r.parent}:${pcol}_i:w [arrowtail=none, arrowhead=none, class="mk-${head}-${tail}"];\n`;
    else dot += `  ${r.parent}:${pcol}_o:e -> ${r.child}:${ccol}_i:w [arrowtail=none, arrowhead=none, class="mk-${tail}-${head}"];\n`;
  }
  return { dot: dot + '}\n', ext };
}

// ERD SVG: 좌→우 / 위→아래 배치 중 W x H(pt) 영역에 더 크게 들어가는 쪽을 골라 크기를 맞춘다 (최대 1.15배 확대)
let VIZ = null;
async function initViz() { VIZ = await require('@viz-js/viz').instance(); }
// DOT 문자열 → SVG (전체 구조도 등 erDot을 쓰지 않는 도식용)
function dotSvg(dot, engine = 'dot') { return VIZ.renderString(dot, { format: 'svg', engine }).replace(/^[\s\S]*?(<svg)/, '$1'); }
function erSvg(ctx, tables, { hideAudit = false, W = 510, H = 600, leftOf = null } = {}) {
  const { dot, ext } = erDot(ctx, tables, { hideAudit, leftOf });
  let best = null;
  for (const dir of ['LR']) { // 직각 선은 좌→우 배치 기준 (위→아래는 쓰지 않음)
    const s = ortho(pill(VIZ.renderString(dot.replace('rankdir=LR', `rankdir=${dir}`), { format: 'svg', engine: 'dot' }).replace(/^[\s\S]*?(<svg)/, '$1')));
    const w0 = parseFloat(s.match(/width="([\d.]+)pt"/)[1]);
    const h0 = parseFloat(s.match(/height="([\d.]+)pt"/)[1]);
    const k0 = Math.min(1.15, W / w0, H / h0);
    if (!best || k0 > best.k) best = { svg: s, w: w0, h: h0, k: k0 };
  }
  const { w, h, k } = best;
  const svg = best.svg.replace(/width="[\d.]+pt"/, `width="${(w * k).toFixed(1)}pt"`).replace(/height="[\d.]+pt"/, `height="${(h * k).toFixed(1)}pt"`);
  return { svg: `<div class="gv">${svg}</div>`, ext };
}

// 영역 전체 ERD: 세부 영역(TableGroup)마다 따로 그린 ERD를 상자에 담아 격자로 배치한다.
// 한 장의 Graphviz 그래프로 그리면 member_account 같은 허브의 자식이 한 줄에 몰려 세로로 아주 길어지므로,
// 세부 영역 사이의 관계는 각 상자 안의 회색 참조 테이블(PK만)로 보여 준다 (세부 영역 ERD와 같은 방식).
// 상자 여러 개(parts: [{w, h}])를 순서대로 격자에 놓는다. 열 수 1~5개 중 W x H 비율에 가장 크게 들어가는 쪽
// 반환: 각 상자의 왼쪽 위 좌표 pos[i] = {x, y}, 전체 크기 tw x th (영역 전체 ERD와 draw.io 파일 공용)
function gridPlace(parts, { W = 1100, H = 680, GAP = 18 } = {}) {
  let best = null;
  for (let n = 1; n <= Math.min(5, parts.length); n++) {
    const colW = Array(n).fill(0);
    parts.forEach((p, i) => (colW[i % n] = Math.max(colW[i % n], p.w)));
    const rows = [];
    parts.forEach((p, i) => { const r = Math.floor(i / n); rows[r] = Math.max(rows[r] || 0, p.h); });
    const tw = colW.reduce((a, b) => a + b, 0) + GAP * (n - 1);
    const th = rows.reduce((a, b) => a + b, 0) + GAP * (rows.length - 1);
    const k = Math.min(W / tw, H / th);
    if (!best || k > best.k) best = { n, colW, rows, tw, th, k };
  }
  const { n, colW, rows, tw, th } = best;
  const pos = parts.map((p, i) => {
    const col = i % n, row = Math.floor(i / n);
    return {
      x: colW.slice(0, col).reduce((a, b) => a + b, 0) + GAP * col,
      y: rows.slice(0, row).reduce((a, b) => a + b, 0) + GAP * row,
    };
  });
  return { pos, tw, th };
}

// clusters: [{ name, label, tables }], W x H(pt) 화면 비율에 가장 크게 들어가는 열 수를 고른다
function areaSvg(ctx, clusters, { hideAudit = false, W = 1100, H = 680 } = {}) {
  const PAD = 12, LABEL = 22, GAP = 18;
  const ext = new Set();
  const all = new Set(clusters.flatMap((c) => c.tables));
  const cand = clusters.map((c, i) => {
    const { dot, ext: e } = erDot(ctx, c.tables, { hideAudit });
    e.filter((t) => !all.has(t)).forEach((t) => ext.add(t));
    // 각 묶음은 좌→우 / 위→아래 두 가지로 그려 두고, 아래에서 상자 배치와 함께 고른다
    const cands = ['LR'].map((dir) => {
      const s = ortho(pill(VIZ.renderString(dot.replace('rankdir=LR', `rankdir=${dir}`), { format: 'svg', engine: 'dot' }).replace(/^[\s\S]*?(<svg)/, '$1')));
      const w = parseFloat(s.match(/width="([\d.]+)pt"/)[1]);
      const h = parseFloat(s.match(/height="([\d.]+)pt"/)[1]);
      // 묶음마다 id 접두사를 달아 겹치지 않게 하고, 바깥 svg 안에 넣을 수 있도록 크기 속성을 뺀다
      const inner = s
        .replace(/ id="/g, ` id="c${i}_`)
        // data-cluster: 웹페이지 드래그 배치의 노드 키(묶음/테이블), overflow: 상자 밖으로 끌어도 잘리지 않게
        .replace(/<svg[^>]*?(viewBox="[^"]+")[^>]*>/, (m, vb) => `<svg ${vb} data-cluster="${c.name}" overflow="visible" @XYWH@>`);
      return { c, inner, w: w + PAD * 2, h: h + PAD * 2 + LABEL };
    });
    return cands;
  });
  // 묶음별 방향(좌→우/위→아래) 조합 × 열 수 중 W x H 화면에 가장 크게 들어가는 배치.
  // 크기가 비슷하면(5% 이내) 상자를 가로로 더 많이 늘어놓는 쪽 (사용자 요청: 세로로 길어지지 않게)
  let best = null;
  for (let m = 0; m < 1 << (cand[0].length > 1 ? cand.length : 0); m++) { // 방향 후보가 하나(좌→우)면 한 번
    const ps = cand.map((cs, i) => cs[(m >> i) & 1]);
    const g = gridPlace(ps, { W, H, GAP });
    const k = Math.min(W / g.tw, H / g.th);
    if (!best || k > best.k * 1.05 || (k > best.k * 0.95 && g.th < best.g.th)) best = { ps, g, k };
  }
  const parts = best.ps;
  const { pos, tw, th } = best.g;
  let body = '';
  parts.forEach((p, i) => {
    const { x, y } = pos[i];
    const iw = p.w - PAD * 2, ih = p.h - PAD * 2 - LABEL;
    body += `<g class="cluster"><title>cluster_${p.c.name}</title>
<rect x="${x}" y="${y}" width="${p.w}" height="${p.h}" fill="none" stroke="#cccccc" stroke-width="1"/>
<text x="${x + PAD}" y="${y + 17}" font-family="Malgun Gothic" font-size="13" font-weight="700" fill="#111111">${p.c.label}</text></g>
${p.inner.replace('@XYWH@', `x="${x + PAD}" y="${y + PAD + LABEL}" width="${iw}" height="${ih}"`)}\n`;
  });
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${tw.toFixed(1)}pt" height="${th.toFixed(1)}pt" viewBox="0 0 ${tw.toFixed(1)} ${th.toFixed(1)}">\n${body}</svg>`;
  return { svg, ext: [...ext] };
}

// 영역: TableGroup 이름 접두사로 구분 (쇼핑 흐름 순서). 전체 설계서와 ERD 웹페이지 공용
// color/fill은 ERD 웹페이지 전체 구조도 색 (화면 CSS --s1~--s8과 같은 순서)
// 테이블이 아직 없는 영역은 ERD 웹페이지·draw.io에서 건너뛴다
const AREAS = [
  { prefix: 'member', name: '회원', color: '#4F6378', fill: '#F7F7F7', desc: '회원 · 소셜 연동 · 체형 · 배송지 · 등급 · 보안 · 취향' },
  { prefix: 'brand', name: '브랜드', color: '#7D6C4F', fill: '#F7F7F7', desc: '입점사(사업자) · 입점 브랜드 · 브랜드 찜 · 브랜드 관리자 · 배송 정책 · 정산 · 매출 목표' },
  { prefix: 'product', name: '상품', color: '#5E7663', fill: '#F7F7F7', desc: '상품 · 검수 · 컬러 · 옵션(재고) · 기준 데이터 · 실측 · 정보 고시 · 찜 · 재입고 알림' },
  { prefix: 'order', name: '주문', color: '#8E5D4C', fill: '#F7F7F7', desc: '장바구니 · 주문 · 주문 배송지 · 브랜드별 묶음 · 주문 상세' },
  { prefix: 'payment', name: '결제', color: '#5A5F80', fill: '#F7F7F7', desc: '결제 원장(승인·취소, 취소 사유·환불 계좌) · 카드·가상계좌 정보 · 결제 취소 상세 · 현금영수증' },
  { prefix: 'delivery', name: '배송', color: '#1B4E53', fill: '#F7F7F7', desc: '출고(송장) · 출고 상세 · 배송 추적 이력 · 택배사' },
  { prefix: 'benefit', name: '혜택', color: '#7A6A3A', fill: '#F7F7F7', desc: '쿠폰 · 회원 쿠폰 · 주문 쿠폰 사용·배분 · 포인트 · 포인트 내역' },
  { prefix: 'community', name: '커뮤니티', color: '#6E5A78', fill: '#F7F7F7', desc: '상품 리뷰 · 리뷰 사진 · 브랜드 답글 · 도움돼요' },
  { prefix: 'common', name: '공통', color: '#5C5C5C', fill: '#F7F7F7', desc: '공통 코드 그룹 · 공통 코드 (상태·유형 코드 사전)' },
  { prefix: 'admin', name: '운영', color: '#4D4D57', fill: '#F7F7F7', desc: '운영자 계정 · 역할과 권한 · 권한 이력 · 접속 기록 · 방문 통계 · 매출 목표' },
];
const areaOf = (groupName) => AREAS.find((a) => groupName.startsWith(a.prefix + '_'));

// 영역(TableGroup)별 설명: 전체 설계서와 ERD 웹페이지 공용
const groupDesc = {
  member_basic: '구매 고객 계정(자체 가입·본인인증 필수·프로필·가입 경로·상태), 1:1 확장(로그인 상태: 마지막 로그인·잠금·휴면 안내 / 체형: 사이즈 추천·비슷한 체형 리뷰 / 환불 계좌 / 탈퇴 정보: 사유·의견), 소셜 로그인 계정(제공자별 1개, 소셜 로그인·연동), 배송지(기본 배송지 1개), 선호 스타일(가입 때 최대 3개) + 스타일 기준표.',
  admin_basic: '운영자(개인별 계정·OTP 2차 인증·역할 1개) → 로그인 상태(1:1, 5회 실패 잠금은 최고관리자가 해제) · 세션(자동 로그인 기기 1대 = 1행) · 권한 이력(부여·변경·말소, 3년 보관) · 접속 기록(로그인·고객 정보 조회/가림 해제/다운로드/수정, 2년 보관), 기준표: 운영자 역할 → 역할 권한(행이 있으면 할 수 있음).',
  admin_visit: '일별 방문(한 방문자의 하루 = 1행, 페이지뷰는 수만 올림) → 운영자 대시보드의 방문자·페이지뷰 그래프. 회원 아이디·접속 IP 없이, 90일 보관. 일별 화면 체류·일별 상품 체류는 머문 시간의 합계만(누가 봤는지 없음) → 방문 통계·상품 관심도.',
  admin_goal: '쇼핑몰 전체의 한 달 매출 목표(월 1행) → 운영자 대시보드의 달성률 게이지. 달성률은 저장하지 않고 결제 원장에서 계산.',
  brand_goal: '브랜드마다 정하는 한 달 매출 목표(브랜드 × 월 1행) → 브랜드 관리자 센터 대시보드의 달성률 게이지. 달성률은 저장하지 않고 주문에서 계산.',
  brand_seller: '입점사(계약·정산 주체 사업자, 브랜드 여러 개: 상호·대표자·사업자등록번호·통신판매업 신고번호·사업장 주소·고객센터 = 판매자 정보, 과세 유형, 거래 상태) → 입점사 상태 이력(계약·거래 정지·해지, 운영자 사유).',
  brand_basic: '입점 브랜드(아이디·입점사·한글/영문명·유형·로고·배너 이미지·상품 고시 A/S·품질보증 기본값·입점 상태·찜 수 캐시) → 브랜드 상태 이력(입점·일시 중지·퇴점, 처리 주체·사유), 회원의 브랜드 찜.',
  brand_account: '브랜드 관리자(입점사 직원 계정: 대표 관리자/담당자, 상태·퇴사, 2차 인증용 휴대폰) → 로그인 상태(1:1, 실패 횟수·잠금) · 세션(자동 로그인 기기 1대 = 1행) · 담당 브랜드(같은 입점사만, 복합 FK) · 접속 기록(로그인·고객 정보 조회/다운로드/수정, 2년 보관).',
  product_master: '카테고리(계층형 4단계까지, 품목 유형·고시 유형 기본값, 성별 구분 없음), 필터용 표준 색상(색상값)·표준 소재·표준 세탁 기호(ISO 3758 41개, 물세탁·표백·건조기·자연 건조·다림질·드라이클리닝·웨트클리닝 분류). 여성/남성은 상품의 성별로 구분.',
  brand_shipping: '브랜드 배송 정책(1:1: 기본 배송비·무료 배송 기준·제주/도서산간 추가 배송비·반품/교환 배송비·반품 주소) + 플랫폼 공통 추가 배송비 지역 우편번호(제주/도서산간). 주문 때 계산한 결과는 주문 브랜드에 고정.',
  brand_settle: '정산(입점사 × 월 1장: 상품 금액·브랜드 부담 할인·수수료·부가세·배송비·조정 → 정산 금액, 집계/확정/지급 완료/보류, 지급 계좌 스냅샷·세금계산서) → 정산 상세(구매 확정 판매 +·정산 후 환불 −·배송비·반품·교환 배송비·조정, 한 번만 정산 UNIQUE). 입점사 수수료율(적용 시작일 이력, 주문 상세에 스냅샷) · 정산 계좌(1:1).',
  product_basic: '상품(브랜드·말단 카테고리·성별·정가/판매가·검수 상태·판매 상태, 검수 요청·승인·반려 이력)과 상세페이지(1:1, 상세 이미지는 본문 HTML) → 컬러(브랜드 색 이름 + 표준 색상) · 사이즈(S/M/230, 정렬) → 옵션(컬러 × 사이즈, 재고), 갤러리 이미지, 소재(부위별 혼용률), 세탁 방법(분류마다 기호 1개), 상품 집계(1:1 캐시: 찜 수·리뷰 수·별점·사이즈 평가 수).',
  product_notice: '상품정보제공 고시(상품 1:1). 공통 항목(소재·치수·제조자/수입자·제조국·취급 주의사항·품질보증기준·A/S) + 유형별 항목(종류·색상·중량·제조연월·주요 사양·보증서)을 고시 유형에 따라 CHECK로 필수. 값은 브랜드 문구 그대로.',
  product_stock: '옵션 재고(옵션 1:1, 판매 가능 재고 수량, 주문마다 바뀌어 옵션에서 분리) → 바뀔 때마다 남기는 상품 재고 이력. 결제 요청 시 차감, 결제 실패·입금 기한 초과·결제 취소 시 복원, 반품·교환은 브랜드 검수 후 재입고, 교환 승인 시 교환 옵션 차감. 변경 후 재고와 주문 상세·신청 상세·결제 취소 상세 연결.',
  product_customer: '회원 찜 목록(상품 단위, 회원당 상품 1번, 찜 당시 판매가로 가격 인하 표시·알림). 상품 찜 수 캐시의 원본. 재입고 알림 신청(회원-옵션, 품절 옵션에만, 재고가 다시 생기면 한 번 발송).',
  product_search: '상품 검색 1번 = 검색 기록 1행(회원·비회원, 방문자 키로 연달아 검색 묶기, 90일 보관). 매일 배치가 같은 방문자가 30분 안에 이어 검색한 단어로 연관 검색어를 다시 계산하고, 운영자가 지정·숨김.',
  order_cart: '회원 장바구니(옵션 단위, 같은 옵션은 수량 증가). 가격·할인·배송비·브랜드별 합계는 화면에서 현재가로 계산. 비회원 장바구니는 브라우저 저장.',
  order_cancel: '결제 완료 후 출고 전 취소 신청(주문 브랜드 1개 단위). 주문 접수 상품만이면 바로 취소, 상품 준비중이 있으면 브랜드가 승인·거부. 승인되면 결제 취소 내역(환불·재고 복원)으로 이어짐. 신청 상세는 주문 상세 × 수량. 비회원 환불 계좌는 신청이 끝날 때까지만 둠. 처리 이력은 상태 변경과 사후 처리(환불 완료·실패, 재고 복원)를 한 타임라인으로(처리 주체·시점·사유).',
  order_basic: '주문(결제 1번, 회원·비회원, 주문자 스냅샷, 금액 합계, 결제 단계 상태) → 주문 브랜드(브랜드별 합계·배송비) → 주문 상세(옵션 스냅샷·할인 배분·진행 상태), 주문 배송지(1:1 스냅샷)·주문 배송지 변경 이력(바뀌기 전 값), 주문 상세 상태 이력(되돌리기·처리 주체·사유), 주문 번호 채번(주문일자별 일련번호, 동시 주문 대응).',
  delivery_basic: '주문 브랜드 → 출고(송장 1개, 분할 출고 허용·합포장 없음, 출고 준비/배송 대기/배송중/배송 완료) → 출고 상세(주문 상세 × 수량), 배송 추적 이력(택배사 웹훅 이벤트), 택배사 기준표. 배송 완료 7일 후 자동 구매 확정.',
  member_terms: '약관(유형·버전·시행일시) → 회원 약관 동의(동의·철회마다 1행, 증명용) + 회원 알림 설정(채널별 광고 수신, 야간 푸시, 2년 재확인, 찜 알림). 주문 때 동의는 주문 약관 동의.',
  benefit_coupon: '쿠폰(정률/정액, 상품·장바구니·배송비, 플랫폼·브랜드 부담, 내려받기·자동·번호·지급) → 적용 대상(상품·카테고리 포함/제외) → 회원 쿠폰(1장, 사용 기한) → 주문 쿠폰 사용 → 주문 상세 쿠폰 배분(부분 취소·정산 근거).',
  benefit_point: '회원 포인트 잔액(1:1) → 포인트 내역(적립·사용·환원·회수·소멸, 적립분별 남은 포인트·만료일시로 먼저 끝나는 것부터 사용).',
  common_code: '공통 코드 그룹(주문 상태·결제 수단처럼 코드 묶음) → 공통 코드(컬럼에 저장되는 영문 코드와 화면 표시 이름·정렬·사용 여부). 컬럼은 varchar + CHECK로 값을 막고, 공통 코드는 코드 사전·화면 표시를 맡음. 속성이 많은 코드는 따로 기준표.',
  community_question: '상품 상세의 Q&A. 회원이 상품에 묻고(유형·비밀글, 사지 않아도 가능) 브랜드 관리자가 답변 1개(1:1). 답변 전까지만 고칠 수 있고, 숨김은 운영자.',
  community_review: '구매한 주문 상세 1줄에 리뷰 1개(별점·내용·사이즈/발볼 평가·작성 당시 체형 스냅샷) → 리뷰 사진, 브랜드 답글(1:1), 도움돼요. 상품 집계(리뷰 수·별점 합계·평균·사이즈 평가 수)를 같은 트랜잭션에서 갱신.',
  delivery_claim: '반품·교환 신청(주문 브랜드 1개, 사유·귀책·배송비 스냅샷, 신청/회수중/회수 완료/재배송중/완료/거부/철회, 비회원 환불 계좌는 끝날 때까지만) → 회수 정보(1:1, 회수지·회수 송장) · 신청 상세(주문 상세 × 수량, 검수 승인 수량, 교환 옵션) · 처리 이력. 반품 환불은 결제 취소 내역, 교환 배송비는 별도 결제, 교환 재배송은 출고로 연결.',
  payment_basic: '결제 원장(승인 +·취소 − 거래마다 1행, 주문별 완료 행 SUM = 남은 결제 금액, 수단 1개, 주문당 완료 승인 1개, 반품·교환 배송비 결제는 결제 유형으로 구분, 취소 행에 취소 신청·반품 연결·사유·환불 계좌)과 1:1 정보(카드: 카드사·마스킹 번호·할부·승인번호 / 가상계좌: 은행·계좌·입금 기한) → 결제 취소 상세(회차에 포함된 주문 상세·수량·포인트 환원·배송비 환불/차감). 현금영수증(현금성 결제의 발급·부분 취소 발급 기록, 용도·발급 번호·공급가액/부가세·국세청 승인번호).',
  product_measure:'상품 사이즈(상품 기본) × 실측 항목 = 실측값(cm). 실측 항목 기준표 → 카테고리별 실측 항목(가장 가까운 상위 카테고리). 사이즈 정보 표와 사이즈 추천의 근거.',
  member_security: '회원 상태 이력(정지·휴면·탈퇴, 누가·왜) · 로그인 기록(성공·실패, 접속 IP, 통신비밀보호법 3개월) · 자동 로그인 세션(기기별 리프레시 토큰 해시, 다른 기기 로그아웃) · 일회용 인증 토큰(비밀번호 재설정·이메일 변경·휴면 해제) · 비밀번호 이력(최근 3개 재사용 금지).',
  member_grading: '회원 등급 기준표(GREEN/BLUE/GOLD/BLACK, 최소 점수·적립률), 등급별 혜택 목록, 등급 이력(가입·월 산정·예외 승급·관리자 조정, 산정 당시 점수). 회원등급점수 = 최근 6개월 배송완료 금액 + 활동포인트.',
};

// ---------- HTML 머리말 / Mermaid 초기화 ----------
const head = (title) => `<!doctype html><html lang="ko"><head><meta charset="utf-8">
<title>${esc(title)}</title>
<style>${fs.readFileSync(path.join(__dirname, 'style.css'), 'utf8')}</style>
<script src="../node_modules/mermaid/dist/mermaid.min.js"></script>
</head><body>`;

const mermaidInit = `<script>
  mermaid.initialize({
    startOnLoad: false, securityLevel: 'loose', theme: 'base',
    themeVariables: {
      fontFamily: 'Malgun Gothic, sans-serif', fontSize: '13px',
      primaryColor: '#FFFFFF', primaryBorderColor: '#111111', primaryTextColor: '#111111',
      lineColor: '#555555', secondaryColor: '#F5F5F5', tertiaryColor: '#FFFFFF',
      noteBkgColor: '#F5F5F5', noteBorderColor: '#999999', actorBkg: '#FFFFFF', actorBorder: '#111111'
    },
    flowchart: { useMaxWidth: true, curve: 'basis', htmlLabels: true },
    state: { useMaxWidth: true }
  });
  mermaid.run({ querySelector: '.mermaid' }).then(() => { window.__done = true; })
    .catch((e) => { window.__err = String(e); window.__done = true; });
</script>`;

// ---------- HTML → PDF ----------
// name: 중간 HTML 파일 이름 (.build/<name>.html), footer: 페이지 하단 왼쪽 문구 (생략 시 바닥글 없음)
// 용지 크기·방향은 각 문서 CSS의 @page를 따른다 (preferCSSPageSize)
async function renderPdf({ html, name, outPdf, footer, previewDir }) {
  fs.mkdirSync(path.join(__dirname, '.build'), { recursive: true });
  const htmlPath = path.join(__dirname, '.build', `${name}.html`);
  fs.writeFileSync(htmlPath, html, 'utf8');
  const browser = await puppeteer.launch({ executablePath: findChrome(), headless: true });
  const page = await browser.newPage();
  page.on('console', (m) => { if (m.type() === 'error') console.log('console:', m.text()); });
  await page.goto('file:///' + htmlPath.replace(/\\/g, '/'), { waitUntil: 'load' });
  await page.waitForFunction('window.__done === true', { timeout: 120000 });
  const err = await page.evaluate('window.__err');
  if (err) console.log('MERMAID ERROR:', err);
  const failed = await page.evaluate(() => [...document.querySelectorAll('.mermaid')].filter((e) => !e.querySelector('svg')).length);
  console.log('diagrams=', await page.evaluate(() => document.querySelectorAll('.mermaid svg').length), 'failed=', failed);
  await page.pdf({
    path: outPdf, format: 'A4', printBackground: true, preferCSSPageSize: true,
    // footer가 없으면(발표 자료) 머리글·바닥글 없이 페이지 여백 0으로 출력
    displayHeaderFooter: !!footer, headerTemplate: '<div></div>',
    footerTemplate: `<div style="width:100%;font-size:7.5px;color:#8795A1;font-family:Malgun Gothic;padding:0 12mm;display:flex;justify-content:space-between"><span>${esc(footer)}</span><span><span class="pageNumber"></span> / <span class="totalPages"></span></span></div>`,
  });
  if (previewDir) {
    // 미리보기: A4 본문 폭(약 703px)으로 표지·목차와 도식만 PNG로 캡처
    fs.mkdirSync(previewDir, { recursive: true });
    await page.emulateMediaType('print');
    await page.setViewport({ width: 703, height: 1000, deviceScaleFactor: 1 });
    await new Promise((r) => setTimeout(r, 500));
    let n = 0;
    for (const el of await page.$$('.cover, .toc, .fig')) await el.screenshot({ path: path.join(previewDir, `fig${String(n++).padStart(2, '0')}.png`) });
    console.log('previews', n);
  }
  await browser.close();
  if (failed) process.exitCode = 1;
  console.log('PDF', outPdf);
}

module.exports = { orthoCheck, ROOT, esc, noteOf, logicalOf, areaSvg, gridPlace, mm, fig, load, AUDIT, isAdminAudit, initViz, erSvg, dotSvg, head, mermaidInit, renderPdf, groupDesc, AREAS, areaOf };
